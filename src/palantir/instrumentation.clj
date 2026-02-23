(ns palantir.instrumentation
  (:require [clojure.string :as str]
            [palantir.queue :as queue]
            [palantir.config :as config]))

(defonce registry (atom {}))

(defn traced? [v]
  (:instrument/trace (meta v)))

(defn metered? [v]
  (:instrument/metric (meta v)))

(defn instrumented? [v]
  (or (traced? v) (metered? v)))

(defn- stack-trace-lines [e]
  (let [st (->> (.getStackTrace e)
                vec
                (take 50))]
    (str/join "\n" (map str st))))

(defn- now-local []
  (-> (java.time.Instant/now)
        (.atZone (java.time.ZoneId/systemDefault))
        .toString))

(defn register! [v original-fn]
  (swap! registry assoc v {:original-fn original-fn
                            :sym (symbol v)}))

(defn registered? [v]
  (contains? @registry v))

(defn original-fn [v]
  (get-in @registry [v :original-fn]))

(defn unregister! [v]
  (swap! registry dissoc v))

(defn wrap-fn [sym v f]
  (let [do-trace? (traced? v)
        do-metric? (metered? v)]
    (when (or do-trace? do-metric?)
      (fn [& args]
        (let [start (System/nanoTime)]
          (try
            (let [result (apply f args)
                  elapsed (/ (- (System/nanoTime) start) 1e6)]
              (when do-trace?
                (queue/put-entry! {:fn (str sym)
                                   :ns (str (-> v meta :ns))
                                   :args (pr-str args)
                                   :result (pr-str result)
                                   :elapsed-ms elapsed
                                   :error nil
                                   :timestamp (now-local)}))
              (when do-metric?
                (queue/put-entry! {:fn (str sym)
                                   :ns (str (-> v meta :ns))
                                   :args (pr-str args)
                                   :result (pr-str result)
                                   :elapsed-ms elapsed
                                   :error nil
                                   :timestamp (now-local)}))
              result)
            (catch Exception e
              (let [elapsed (/ (- (System/nanoTime) start) 1e6)
                    error-map {:class (str (class e))
                               :message (.getMessage e)
                               :stack-trace (stack-trace-lines e)
                               :cause (when-let [cause (.getCause e)]
                                        {:class (str (class cause))
                                         :message (.getMessage cause)})}]
                (when (or do-trace? do-metric?)
                  (queue/put-entry! {:fn (str sym)
                                     :ns (str (-> v meta :ns))
                                     :args (pr-str args)
                                     :result nil
                                     :elapsed-ms elapsed
                                     :error error-map
                                     :timestamp (now-local)}))
                (throw e)))))))))

(defn instrument-var! [v]
  (when-not (registered? v)
    (let [sym (symbol v)
          f (var-get v)
          wrapped-fn (wrap-fn sym v f)]
      (when wrapped-fn
        (register! v f)
        (alter-var-root v (constantly wrapped-fn))))))

(defn uninstrument-var! [v]
  (when (registered? v)
    (alter-var-root v (constantly (original-fn v)))
    (unregister! v)))

(defn instrument-all! []
  (doseq [ns (all-ns)
          [sym var] (ns-publics ns)
          :when (and (ifn? @var) (instrumented? var))]
    (instrument-var! var)))

(defn uninstrument-all! []
  (doseq [v (keys @registry)]
    (uninstrument-var! v))
  (reset! registry {}))

(defn reinstrument-var! [v]
  (when (instrumented? v)
    (let [sym (symbol v)
          f (var-get v)]
      (register! v f)
      (alter-var-root v (constantly (wrap-fn sym v f))))))

(defn reinstrument-all! []
  (-> @config/config-path config/load-config config/apply-tags!)
  (doseq [v (keys @registry)]
    (reinstrument-var! v)))