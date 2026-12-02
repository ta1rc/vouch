import Foundation
import Testing
@testable import Accountability

struct GoalFormTests {
    private let userID = UUID()
    private let circleID = UUID()

    private func form(at hour: Int, _ minute: Int = 0, minutes: Int = 60) -> GoalForm {
        var form = GoalForm()
        form.title = "  Run 5k  "
        form.windowStart = Calendar.current.date(bySettingHour: hour, minute: minute, second: 0, of: .now)!
        form.windowMinutes = minutes
        return form
    }

    @Test func blankTitleIsInvalid() {
        var form = GoalForm()
        form.title = "   "
        #expect(!form.isValid)
        form.title = "Read"
        #expect(form.isValid)
    }

    @Test func draftTrimsTitleAndComputesWindow() {
        let draft = form(at: 5, 30, minutes: 90).draft(userID: userID, circleID: circleID)
        #expect(draft.title == "Run 5k")
        #expect(draft.windowStart == 330)
        #expect(draft.windowEnd == 420)
        #expect(draft.userID == userID)
        #expect(draft.circleID == circleID)
        #expect(draft.timesPerWeek == nil)
        #expect(draft.targetDate == nil)
    }

    @Test func lateWindowIsClampedToMidnight() {
        let draft = form(at: 23, 30, minutes: 120).draft(userID: userID, circleID: circleID)
        #expect(draft.windowStart == 1410)
        #expect(draft.windowEnd == 1440)
    }

    @Test func windowCanBeTurnedOff() {
        var f = form(at: 6)
        f.hasWindow = false
        let draft = f.draft(userID: userID, circleID: circleID)
        #expect(draft.windowStart == nil)
        #expect(draft.windowEnd == nil)
    }

    @Test func weeklyGoalCarriesCount() {
        var f = form(at: 6)
        f.cadence = .weekly
        f.timesPerWeek = 4
        #expect(f.draft(userID: userID, circleID: circleID).timesPerWeek == 4)
    }

    @Test func overallGoalHasTargetDateAndNoWindow() {
        var f = form(at: 6)
        f.cadence = .overall
        f.targetDate = ISO8601DateFormatter().date(from: "2027-03-15T12:00:00Z")!
        let draft = f.draft(userID: userID, circleID: circleID)
        #expect(draft.targetDate == "2027-03-15")
        #expect(draft.windowStart == nil)
        #expect(draft.windowEnd == nil)
    }

    @Test func draftEncodesSnakeCaseForTheServer() throws {
        let data = try JSONEncoder().encode(form(at: 6).draft(userID: userID, circleID: circleID))
        let json = try #require(JSONSerialization.jsonObject(with: data) as? [String: Any])
        #expect(json["window_start"] as? Int == 360)
        #expect(json["user_id"] != nil)
        #expect(json["circle_id"] != nil)
        #expect(json["windowStart"] == nil)
    }
}
