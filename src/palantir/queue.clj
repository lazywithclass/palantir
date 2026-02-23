(ns palantir.queue
  (:require [clojure.core.async :as async]))

(defonce channel (atom nil))
(defonce consumer (atom nil))

(defn put-entry! [entry]
  (when-let [ch @channel]
    (let [[put-ok?] (async/alts!! [(async/>!! ch entry) (async/timeout 0)])]
      (when (not put-ok?)
        (binding [*out* *err*]
          (println "[palantir] Queue full, dropping entry for" (:fn entry)))))))

(defn start-consumer! [sink]
  (let [ch (async/chan 1024)]
    (reset! channel ch)
    (reset! consumer
            (async/go-loop []
              (if-let [entry (async/<! ch)]
                (do
                  (try
                    (require 'palantir.storage)
                    ((resolve 'palantir.storage/write!) sink entry)
                    (catch Exception e
                      (binding [*out* *err*]
                        (println "[palantir] Error writing entry:" e))))
                  (recur))
                :channel-closed)))))

(defn stop-consumer! []
  (when-let [ch @channel]
    (async/close! ch))
  (reset! channel nil)
  (reset! consumer nil))