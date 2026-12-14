(ns leihs.admin.resources.users.user.totp
  "Status and reset of the TOTP second factor of a user."
  (:require
   [cljs.core.async :as async :refer [<! go]]
   [leihs.admin.common.http-client.core :as http-client]
   [leihs.admin.paths :as paths :refer [path]]
   [leihs.admin.resources.users.user.core :as user-core :refer [user-data*
                                                                user-id*]]
   [leihs.core.auth.core :as auth]
   [react-bootstrap :as react-bootstrap :refer [Button]]))

(def confirm-message
  (str "The second factor will be removed and the user signed out. "
       "They set it up again on the next sign-in. Proceed?"))

(defn reset [& _]
  (when (js/confirm confirm-message)
    (go (when (some->
               {:url (path :user-totp {:user-id @user-id*})
                :method :delete
                :chan (async/chan)}
               http-client/request :chan <!
               http-client/filter-success!)
          (swap! user-core/cache* update @user-core/path*
                 assoc :totp_exists false :totp_confirmed_at nil :totp_locked_until nil)))))

(defn reset-button []
  (when (and (:totp_exists @user-data*)
             (auth/allowed? [user-core/modifieable?]))
    [:> Button {:variant "warning" :className "reset-totp" :on-click reset}
     "Reset Second Factor"]))
