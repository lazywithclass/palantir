(defproject palantir "0.1.0-SNAPSHOT"
  :description "Observability framework for Clojure"
  :url "http://example.com/FIXME"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.11.1"]
                 [org.clojure/core.async "1.6.681"]
                 [org.xerial/sqlite-jdbc "3.45.1.0"]
                 [com.github.seancorfield/next.jdbc "1.3.925"]]
  :repl-options {:init-ns palantir.core}
  :main palantir.cli
  :profiles {:uberjar {:aot :all}})
