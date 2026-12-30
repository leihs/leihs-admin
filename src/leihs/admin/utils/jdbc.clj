(ns leihs.admin.utils.jdbc
  (:refer-clojure :exclude [str keyword])
  (:require
   [leihs.core.core :refer [str]]
   [next.jdbc.sql :refer [insert! query update!] :rename {query jdbc-query,
                                                          insert! jdbc-insert!,
                                                          update! jdbc-update!}]))

(defn assert-column-names!
  "The keys of the values become the names of columns in the statement,
  so they must be plain names."
  [values]
  (doseq [k (keys values)]
    (when-not (re-matches #"[a-z_][a-z0-9_]*" (name k))
      (throw (ex-info "The name of an attribute is not valid." {:status 422})))))

(defn insert-or-update! [tx table where-clause values]
  (assert-column-names! values)
  (let [[clause & params] where-clause]
    (if (first (jdbc-query
                tx
                (concat [(str "SELECT 1 FROM " table " WHERE " clause)]
                        params)))
      (jdbc-update! tx table values where-clause)
      (jdbc-insert! tx table values))))

;#### debug ###################################################################

;(debug/debug-ns *ns*)
