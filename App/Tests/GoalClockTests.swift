import Foundation
import Testing
@testable import Accountability

private let kolkata = TimeZone(identifier: "Asia/Kolkata")!
private let newYork = TimeZone(identifier: "America/New_York")!

/// 2026-12-02 06:00 in Pune (00:30 UTC).
private let sixAMInPune = ISO8601DateFormatter().date(from: "2026-12-02T00:30:00Z")!

private func goal(
    id: UUID = UUID(),
    window: (Int, Int)? = (330, 390),
    zone: TimeZone = kolkata,
    cadence: Cadence = .daily
) -> Goal {
    Goal(
        id: id, userID: UUID(), circleID: UUID(), title: "Run", category: .run, cadence: cadence,
        timesPerWeek: cadence == .weekly ? 3 : nil, windowStart: window?.0, windowEnd: window?.1,
        timezone: zone.identifier, targetDate: nil
    )
}

private func checkIn(for goal: Goal, day: String) -> CheckIn {
    CheckIn(
        id: UUID(), goalID: goal.id, userID: goal.userID, circleID: goal.circleID,
        photoPath: "x.jpg", note: nil, capturedAt: sixAMInPune, localDay: day
    )
}

struct DayWindowTests {
    @Test func includesStartExcludesEnd() {
        let window = DayWindow(start: 330, end: 390)
        #expect(window.contains(minute: 330))
        #expect(window.contains(minute: 389))
        #expect(!window.contains(minute: 390))
        #expect(!window.contains(minute: 329))
    }
}

struct GoalClockTests {
    @Test func minuteOfDayUsesGoalTimeZone() {
        #expect(GoalClock.minuteOfDay(sixAMInPune, in: kolkata) == 360)
        // Same instant is 19:30 the previous evening in New York.
        #expect(GoalClock.minuteOfDay(sixAMInPune, in: newYork) == 19 * 60 + 30)
    }

    @Test func dayStringUsesGoalTimeZone() {
        #expect(GoalClock.dayString(sixAMInPune, in: kolkata) == "2026-12-02")
        #expect(GoalClock.dayString(sixAMInPune, in: newYork) == "2026-12-01")
    }

    @Test func openWindowReportsMinutesLeft() {
        let status = GoalClock.status(for: goal(), checkIns: [], now: sixAMInPune)
        #expect(status == .open(closesInMinutes: 30))
        #expect(status.canCapture)
    }

    @Test func beforeWindowIsUpcoming() {
        let status = GoalClock.status(for: goal(window: (420, 480)), checkIns: [], now: sixAMInPune)
        #expect(status == .upcoming(opensAt: 420))
        #expect(!status.canCapture)
    }

    @Test func afterWindowIsMissed() {
        let status = GoalClock.status(for: goal(window: (300, 345)), checkIns: [], now: sixAMInPune)
        #expect(status == .missed)
        #expect(!status.canCapture)
    }

    @Test func noWindowMeansAnytime() {
        let status = GoalClock.status(for: goal(window: nil), checkIns: [], now: sixAMInPune)
        #expect(status == .anytime)
        #expect(status.canCapture)
    }

    @Test func todaysCheckInSealsTheGoal() {
        let g = goal()
        let proof = checkIn(for: g, day: "2026-12-02")
        #expect(GoalClock.status(for: g, checkIns: [proof], now: sixAMInPune) == .sealed(proof))
    }

    @Test func yesterdaysCheckInDoesNotSealToday() {
        let g = goal()
        let old = checkIn(for: g, day: "2026-12-01")
        #expect(GoalClock.status(for: g, checkIns: [old], now: sixAMInPune) == .open(closesInMinutes: 30))
    }

    @Test func anotherGoalsCheckInDoesNotSealThisOne() {
        let proof = checkIn(for: goal(), day: "2026-12-02")
        #expect(GoalClock.status(for: goal(), checkIns: [proof], now: sixAMInPune) == .open(closesInMinutes: 30))
    }

    @Test func weekCountStartsOnMonday() {
        // 2026-12-02 is a Wednesday; the week began Monday 2026-11-30.
        let g = goal(cadence: .weekly)
        let proofs = ["2026-11-29", "2026-11-30", "2026-12-01", "2026-12-02"].map { checkIn(for: g, day: $0) }
        #expect(GoalClock.countThisWeek(for: g, checkIns: proofs, now: sixAMInPune) == 3)
    }
}
