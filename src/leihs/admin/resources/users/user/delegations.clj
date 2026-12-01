(ns leihs.admin.resources.users.user.delegations
  (:require
   [honey.sql :refer [format] :rename {format sql-format}]
   [honey.sql.helpers :as sql]
   [leihs.admin.resources.users.user.core :refer [sql-merge-unique-user]]
   [next.jdbc.sql :refer [query] :rename {query jdbc-query}]))

(defn responsible-delegations-query [uid]
  (-> (sql/select [:delegations.id :delegation_id]
                  [:delegations.firstname :delegation_name]
                  [:inventory_pools.id :inventory_pool_id]
                  [:inventory_pools.name :inventory_pool_name])
      (sql/from :users)
      (sql-merge-unique-user uid)
      (sql/join [:users :delegations]
                [:= :delegations.delegator_user_id :users.id])
      (sql/left-join :access_rights
                     [:= :access_rights.user_id :delegations.id])
      (sql/left-join :inventory_pools
                     [:= :access_rights.inventory_pool_id :inventory_pools.id])
      (sql/order-by :delegations.firstname :inventory_pools.name)
      sql-format))

(defn responsible-delegations
  [{tx :tx {uid :user-id} :route-params}]
  {:body {:responsible-delegations
          (->> uid responsible-delegations-query (jdbc-query tx))}})

(defn routes [request]
  (case (:request-method request)
    :get (responsible-delegations request)))
