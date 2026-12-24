require "spec_helper"
require "pry"

feature "Breadcrumbs ", type: :feature do
  context "an admin and a pool" do
    before :each do
      @admin = FactoryBot.create :system_admin
      @pool = FactoryBot.create :inventory_pool
      FactoryBot.create(:direct_access_right,
        inventory_pool_id: @pool.id,
        user_id: FactoryBot.create(:user).id,
        role: "customer")
    end

    context "an system admin via the UI" do
      before(:each) { sign_in_as @admin }

      before do
        visit "/admin/"
        within("aside nav") { click_on "Inventory Pools" }
        click_on(@pool.name)
      end

      scenario "navigates back and forth with browser buttons and checks breadcrumbs" do
        within(".nav-tabs") { click_on "Users" }
        expect(page).to have_css("ol > li", count: 2)

        within("table") { first("tr td.user").click }
        expect(page).to have_css("ol > li", count: 3)

        page.evaluate_script("window.history.back()")
        expect(page).to have_css("ol > li", count: 2)

        page.evaluate_script("window.history.forward()")
        expect(page).to have_css("ol > li", count: 3)
      end
    end
  end
end
