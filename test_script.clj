(ns test-script
  (:require [palantir.core :as palantir]
            [palantir.core :refer [foo]]))

;; Initialize palantir
(println "Initializing palantir...")
(palantir/init! {:config-path "palantir.edn"
                  :db-path "test.db"
                  :queue-size 100})

;; Call the instrumented function multiple times
(println "Calling foo function...")
(foo "Test 1")
(foo "Test 2")
(foo "Test 3")

;; Give time for async processing
(Thread/sleep 1000)

;; Cleanup
(println "Uninitializing palantir...")
(palantir/uninit!)

(println "Done!")