(ns simple-test.core
  (:require [palantir.core :as palantir]))

(defn -main [& args]
  (println "=== Simple Palantir Test ===")
  
  ;; Create a test config
  (spit "test_palantir.edn" "{:instrument/trace [palantir.core/foo]}")
  
  ;; Initialize palantir
  (println "1. Initializing palantir...")
  (palantir/init! {:config-path "test_palantir.edn"
                   :db-path "test.db"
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

  (println "5. To see results, run: java -jar target/palantir-0.1.0-SNAPSHOT-standalone.jar test.db")
  (println "=== Test Complete ===")