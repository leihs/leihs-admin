(ns leihs.admin.resources.users.user.delegations
  (:require
   [cljs.core.async :as async :refer [<! go]]
   [leihs.admin.common.components.table :as table]
   [leihs.admin.common.http-client.core :as http-client]
   [leihs.admin.paths :refer [path]]
   [leihs.admin.resources.inventory-pools.authorization :as pool-auth]
   [leihs.admin.utils.misc :refer [wait-component]]
   [leihs.core.routing.front :as routing]
   [reagent.core :as reagent]))

(defonce data* (reagent/atom nil))

(defn fetch []
  (reset! data* nil)
  (go (reset! data*
              (some->
               {:chan (async/chan)
                :url (path :user-responsible-delegations
                           (:route-params @routing/state*))}
               http-client/request :chan <!
               http-client/filter-success!
               :body :responsible-delegations))))

(defn delegation-td-component [{pool-id :inventory_pool_id
                                delegation-id :delegation_id
                                delegation-name :delegation_name}]
  [:td
   (if (and pool-id
            (pool-auth/current-user-is-some-manager-of-pool? pool-id))
     [:a {:href (path :inventory-pool-delegation
                      {:inventory-pool-id pool-id
                       :delegation-id delegation-id})}
      delegation-name]
     delegation-name)])

(defn table-component []
  [:div.user-responsible-delegations
   [routing/hidden-state-component
    {:did-mount #(fetch)}]
   (if @data*
     [table/container
      {:borders false
       :header [:tr
                [:th "Delegation"]
                [:th "Inventory pool"]]
       :body (for [row @data*]
               [:tr.delegation
                {:key (str (:delegation_id row) (:inventory_pool_id row))}
                [delegation-td-component row]
                [:td (:inventory_pool_name row)]])}]
     [wait-component])])
