(ns integration-test
  (:require [palantir.core :as palantir]))

(defn -main [& args]
  (println "=== Palantir Integration Test ===")
  
  ;; Create a test config
  (spit "test_palantir.edn" "{:instrument/trace [palantir.core/foo]}")
  
  ;; Initialize palantir
  (println "1. Initializing palantir...")
  (palantir/init! {:config-path "test_palantir.edn"
                   :db-path "integration_test.db"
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

  ;; Query the results using CLI
  (println "5. Querying results...")
  (require '[palantir.cli :as cli])
  (cli/-main "integration_test.db")

  (println "=== Test Complete ==="))