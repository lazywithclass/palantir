# Palantir

This framework would allow to add observability to the project it's being used into.

The idea is the following:

* the creator of a piece of software needs observability into their project (for example to leverage this observability to AI agents)
* they then use this framework that would expose the internal data structures 
* data is then searchable by different metrics (for example functions it passed through, namespace, etc.)

## Implementation

When a function is tagged the framework would store data in and data out, to be later queried.
Possibly this data enters a queue which then makes it to a persistent store, which then can be queried.

### Tagging

Functions could be tagged from a palantir.edn defined in the project

Possible implementation

```clojure
(ns my.app.observability
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]))

;; ──────────────────────────────────────────
;; 1. CONFIG
;; ──────────────────────────────────────────

(defn load-config [path]
  (-> path io/resource slurp edn/read-string))

(defn apply-tags! [config]
  (doseq [[tag syms] config
          sym syms
          :let [v (resolve sym)]
          :when v]
    (alter-meta! v assoc tag true)))

;; ──────────────────────────────────────────
;; 2. PREDICATES
;; ──────────────────────────────────────────

(defn traced? [v]  (:instrument/trace  (meta v)))
(defn metered? [v] (:instrument/metric (meta v)))

(defn instrumented? [v]
  (or (traced? v) (metered? v)))

;; ──────────────────────────────────────────
;; 3. TELEMETRY
;; (swap these out for your real backend)
;; ──────────────────────────────────────────

;; TODO at a minimum we should trace the function name, the namespace, the arguments, the return value, timestamp at call time, elapsed
(defn record-trace! [sym elapsed-ms error]
  (if error
    (println (format "[TRACE] %s FAILED after %.2fms — %s" sym elapsed-ms (ex-message error)))
    (println (format "[TRACE] %s completed in %.2fms" sym elapsed-ms))))

(defn record-metric! [sym elapsed-ms error]
  (if error
    (println (format "[METRIC] %s error=1 latency=%.2fms" sym elapsed-ms))
    (println (format "[METRIC] %s error=0 latency=%.2fms" sym elapsed-ms))))

;; ──────────────────────────────────────────
;; 4. WRAPPERS
;; ──────────────────────────────────────────

(defn wrap-fn [sym v f]
  (let [do-trace?  (traced? v)
        do-metric? (metered? v)]
    (fn [& args]
      (let [start (System/nanoTime)]
        (try
          (let [result (apply f args)
                elapsed (/ (- (System/nanoTime) start) 1e6)]
            (when do-trace?  (record-trace!  sym elapsed nil))
            (when do-metric? (record-metric! sym elapsed nil))
            result)
          (catch Exception e
            (let [elapsed (/ (- (System/nanoTime) start) 1e6)]
              (when do-trace?  (record-trace!  sym elapsed e))
              (when do-metric? (record-metric! sym elapsed e))
              (throw e))))))))

;; ──────────────────────────────────────────
;; 5. INSTRUMENTATION
;; ──────────────────────────────────────────

(defn instrument-var! [v]
  (let [sym (symbol v)]
    (alter-var-root v (partial wrap-fn sym v))))

(defn instrument-all! []
  (->> (all-ns)
       (mapcat ns-publics)
       (filter (fn [[_ v]] (instrumented? v)))
       (run! (fn [[_ v]] (instrument-var! v)))))

;; ──────────────────────────────────────────
;; 6. DISCOVERY
;; ──────────────────────────────────────────

(defn instrumented-fns []
  (->> (all-ns)
       (mapcat ns-publics)
       (keep (fn [[_ v]]
               (when (instrumented? v)
                 (let [m (meta v)]
                   {:fn     (str (symbol v))
                    :ns     (str (:ns m))
                    :trace  (boolean (traced? v))
                    :metric (boolean (metered? v))
                    :doc    (:doc m)}))))))

(defn print-instrumented []
  (doseq [{:keys [fn ns trace metric doc]} (instrumented-fns)]
    (println (format "%s/%s  trace=%s metric=%s\n  %s" ns fn trace metric (or doc "no docstring")))))

;; ──────────────────────────────────────────
;; 7. INIT
;; ──────────────────────────────────────────

(defn init! [config-path]
  (-> config-path load-config apply-tags!)
  (instrument-all!))
```

with the following as palantir.edn

```edn
{:instrument/trace  [my.app.fhir/process-bundle
                     my.app.s3/upload-parquet]
 :instrument/metric [my.app.s3/upload-parquet
                     my.app.db/query-encounters]}
```

The reason this matters beyond just reading the EDN directly is that var metadata is queryable at call sites without any config dependency. 
The wrapper code, middleware, or any other part of the system can call (meta #'some-fn) and get the full picture without knowing where the config lives. 
The EDN is loaded once and then "forgotten" — its information has been promoted into the live Clojure image.


### Data Storage

In production environments, for example AWS, instead of a persistent store, the data is still written in the queue and could be sent to a monitoring service like 
CloudWatch, which would allow for real-time monitoring and alerting based on the collected data.

### Hot swapping

The framework would also allow for code instrumentation leveraging nrepl or similar tools, to allow for code hot swapping.

```clojure
;; ──────────────────────────────────────────
;; REGISTRY
;; ──────────────────────────────────────────

(defonce registry (atom {}))

(defn register! [v original-fn]
  (swap! registry assoc v {:original-fn original-fn
                            :sym (symbol v)}))

(defn registered? [v]
  (contains? @registry v))

(defn original-fn [v]
  (get-in @registry [v :original-fn]))

(defn unregister! [v]
  (swap! registry dissoc v))

;; ──────────────────────────────────────────
;; INSTRUMENTATION — redefined to use registry
;; ──────────────────────────────────────────

(defn instrument-var! [v]
  (let [sym (symbol v)
        f   (var-get v)]
    (register! v f)
    (alter-var-root v (constantly (wrap-fn sym v f)))))

(defn uninstrument-var! [v]
  (when (registered? v)
    (alter-var-root v (constantly (original-fn v)))
    (unregister! v)))

(defn uninstrument-all! []
  (run! uninstrument-var! (keys @registry)))

;; ──────────────────────────────────────────
;; HOT SWAP
;; ──────────────────────────────────────────

(defn reinstrument-var! [v]
  (when (instrumented? v)
    (let [sym (symbol v)
          f   (var-get v)]
      (register! v f)
      (alter-var-root v (constantly (wrap-fn sym v f))))))

(defn reinstrument-all! []
  (apply-tags! (load-config *config-path*))
  (->> (keys @registry)
       (run! reinstrument-var!)))

(defn reload! []
  (tnr/refresh :after 'my.app.observability/reinstrument-all!))
```

## CLI

The framework would also provide a CLI to query the data, for example to find out which functions were called, with which arguments, etc.
