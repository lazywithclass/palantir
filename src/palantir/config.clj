(ns palantir.config
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]))

(defonce config-path (atom nil))

(def default-config
  {:config-path "palantir.edn"
   :db-path "palantir.db"
   :queue-size 1024})

(defn load-config [path]
  (let [resource (io/resource path)]
    (if resource
      (-> resource slurp edn/read-string)
      (throw (ex-info (str "Configuration file not found: " path) {:path path})))))

(defn apply-tags! [config]
  (doseq [[tag syms] config
          sym syms
          :let [v (resolve sym)]
          :when v]
    (alter-meta! v assoc tag true)))