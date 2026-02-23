(ns palantir.core
  (:require [palantir.config :as config]
            [palantir.instrumentation :as instrumentation]
            [palantir.queue :as queue]
            [palantir.storage :as storage]))

(defn foo
  "A test function that will be instrumented."
  [x]
  (println x "Hello, World!"))

(defonce sink (atom nil))

(defn init! 
  ([] (init! {}))
  ([opts]
   (let [{:keys [config-path db-path queue-size]}
         (merge config/default-config opts)]
     (reset! config/config-path config-path)
     (let [cfg (config/load-config config-path)]
       (config/apply-tags! cfg)
       (reset! sink (storage/->sqlite-sink db-path))
       (queue/start-consumer! @sink)
       (instrumentation/instrument-all!))
     :initialized)))

(defn uninit! []
  (queue/stop-consumer!)
  (instrumentation/uninstrument-all!)
  (reset! sink nil)
  :stopped)
