(ns demo
  (:require [palantir.core :as palantir]))

(defn -main [& args]
  
  (println "=== Palantir Demo ===")
  
  ;; Create temporary config
  (spit "demo_palantir.edn" "{:instrument/trace [palantir.core/foo]}")
  
  ;; Initialize palantir
  (println "1. Initializing palantir...")
  (palantir/init! {:config-path "demo_palantir.edn"
          :db-path "demo.db"
          :queue-size 100})

  ;; Call the instrumented function
  (println "2. Calling instrumented function...")
  (dotimes [i 3]
    (do
      (palantir.core/foo (str "Test " i))
      (Thread/sleep 100)))

  ;; Give time for async processing
  (println "3. Waiting for async processing...")
  (Thread/sleep 2000)

  ;; Cleanup
  (println "4. Uninitializing palantir...")
  (palantir/uninit!)

  ;; Query the results
  (println "5. Querying results...")
  (println "Run: java -jar target/palantir-0.1.0-SNAPSHOT-standalone.jar demo.db")
  
  (println "=== Demo Complete ==="))