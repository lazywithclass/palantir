(require '[palantir.core :as palantir])

;; Initialize palantir with a separate config that includes foo
(println "Loading custom config...")
(spit "custom_palantir.edn" "{:instrument/trace [palantir.core/foo]}")

(println "Initializing palantir...")
(palantir/init! {:config-path "custom_palantir.edn"
                  :db-path "test.db"
                  :queue-size 100})

(println "Available functions:")
(println "foo function exists:" (resolve 'palantir.core/foo))

(println "Calling foo function...")
(palantir.core/foo "Test 1")

(Thread/sleep 2000)

(println "Uninitializing palantir...")
(palantir/uninit!)

(println "Done!")