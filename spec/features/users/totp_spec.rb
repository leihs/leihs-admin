require "spec_helper"
require "pry"
require "#{File.dirname(__FILE__)}/_shared"

# The TOTP second factor is set up and used in the my service; admin shows
# its status and resets it, e.g. after a lost phone.

def create_totp(user, attrs = {})
  database[:user_totps].insert({user_id: user.id,
                                secret_encrypted: "encrypted",
                                confirmed_at: Time.now}.merge(attrs))
  FactoryBot.create :user_session, user_id: user.id,
    authentication_system_id: "password"
end

def user_totps(user)
  database[:user_totps].where(user_id: user.id)
end

def user_sessions(user)
  database[:user_sessions].where(user_id: user.id)
end

shared_examples :reset_totp_via_ui do
  include_context :sign_in_to_admin
  scenario "the user page shows the second factor and resets it" do
    click_on "Users"
    click_on_first_user target_user
    expect(find(".totp-status")).to have_content "set up"
    expect(find(".totp-status")).not_to have_content "not set up"

    accept_confirm { click_on "Reset Second Factor" }

    expect(find(".totp-status")).to have_content "not set up"
    expect(page).not_to have_content "Reset Second Factor"
    expect(user_totps(target_user)).to be_empty
    expect(user_sessions(target_user)).to be_empty
  end
end

shared_examples :reset_totp_via_api do
  include_context :setup_api
  scenario "resetting the second factor of target_user via API works" do
    resp = @http_client.get "/admin/users/#{target_user[:id]}"
    expect(resp.status).to be == 200
    expect(resp.body["totp_exists"]).to be true
    expect(resp.body["totp_confirmed_at"]).to be

    resp = @http_client.delete "/admin/users/#{target_user[:id]}/totp"
    expect(resp.status).to be == 204
    expect(user_totps(target_user)).to be_empty
    expect(user_sessions(target_user)).to be_empty

    resp = @http_client.get "/admin/users/#{target_user[:id]}"
    expect(resp.body["totp_exists"]).to be false
  end
end

shared_examples :reset_totp_via_api_is_forbidden do
  include_context :setup_api
  scenario "resetting the second factor of target_user via API is forbidden" do
    resp = @http_client.delete "/admin/users/#{target_user[:id]}/totp"
    expect(resp.status).to be == 403
    expect(user_totps(target_user).count).to be == 1
    expect(user_sessions(target_user).count).to be == 1
  end
end

feature "Second factor (TOTP) of users", type: :feature do
  include_context :all_types_of_users

  context "an admin" do
    before(:each) { @current_user = @admin }

    context "and a user with a second factor" do
      let(:target_user) { @user }
      before(:each) { create_totp @user }
      include_examples :reset_totp_via_ui
      include_examples :reset_totp_via_api

      scenario "the user page shows a locked second factor" do
        # signed in already, the included examples bring their contexts
        user_totps(@user).update(locked_until: Time.now + 10.minutes)
        visit "/admin/users/#{@user.id}"
        expect(find(".totp-status")).to have_content "locked"
      end
    end

    context "and a user without a second factor" do
      scenario "the user page offers no reset" do
        sign_in_as @current_user
        visit "/admin/users/#{@user.id}"
        expect(find(".totp-status")).to have_content "not set up"
        expect(page).not_to have_content "Reset Second Factor"
      end
    end

    context "and a system admin with a second factor" do
      let(:target_user) { @system_admin }
      before(:each) { create_totp @system_admin }
      include_examples :reset_totp_via_api_is_forbidden
    end
  end

  context "a system admin" do
    before(:each) { @current_user = @system_admin }

    context "and an other system admin with a second factor" do
      let(:target_user) { @other_system_admin }
      before :each do
        @other_system_admin = FactoryBot.create :system_admin,
          admin_protected: true, system_admin_protected: true
        create_totp @other_system_admin
      end
      include_examples :reset_totp_via_ui
      include_examples :reset_totp_via_api
    end
  end

  context "an inventory manager" do
    before(:each) { @current_user = @manager }

    context "and a user with a second factor" do
      let(:target_user) { @user }
      before(:each) { create_totp @user }
      include_examples :reset_totp_via_api_is_forbidden
    end
  end
end
