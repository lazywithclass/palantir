(ns palantir.storage
  (:require [next.jdbc :as jdbc]))

(defprotocol TelemetrySink
  (write! [this entry]))

(defrecord SQLiteSink [db-path conn]
  TelemetrySink
  (write! [this entry]
    (jdbc/execute! conn
      ["INSERT INTO entries (fn, ns, args, result, elapsed_ms, error, timestamp)
        VALUES (?, ?, ?, ?, ?, ?, ?)"
       (:fn entry)
       (:ns entry)
       (:args entry)
       (:result entry)
       (:elapsed-ms entry)
       (some-> (:error entry) pr-str)
       (:timestamp entry)])))

(defn ->sqlite-sink [path]
  (let [conn (jdbc/get-datasource {:dbtype "sqlite" :dbname path})]
    (jdbc/execute! conn
      ["CREATE TABLE IF NOT EXISTS entries (
         fn TEXT,
         ns TEXT,
         args TEXT,
         result TEXT,
         elapsed_ms REAL,
         error TEXT,
         timestamp TEXT)"])
    (->SQLiteSink path conn)))