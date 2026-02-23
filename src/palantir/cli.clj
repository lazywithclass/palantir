(ns palantir.cli
  (:require [clojure.string :as str]
            [next.jdbc :as jdbc])
  (:gen-class))

(defn query-entries [db-path fn-filter]
  (let [conn (jdbc/get-datasource {:dbtype "sqlite" :dbname db-path})
        query (if fn-filter
                ["SELECT * FROM entries WHERE fn LIKE ? ORDER BY timestamp" (str fn-filter "%")]
                ["SELECT * FROM entries ORDER BY timestamp"])]
    (doseq [row (jdbc/execute! conn query)]
      (println (format "%s | %s | args=%s | result=%s | %.2fms"
                       (:timestamp row)
                       (:fn row)
                       (if (str/blank? (:args row)) "nil" (subs (:args row) 0 (min 100 (count (:args row)))))
                       (if (str/blank? (:result row)) "nil" (subs (:result row) 0 (min 100 (count (:result row)))))
                       (:elapsed_ms row))))))

(defn -main [& args]
  (let [db-path "palantir.db"
        fn-filter (first args)]
    (query-entries db-path fn-filter)))