import Foundation

/// A daily check-in window in minutes since local midnight, e.g. 330...360 for 5:30–6:00.
struct DayWindow: Sendable, Hashable {
    let start: Int
    let end: Int

    func contains(minute: Int) -> Bool { minute >= start && minute < end }

    var label: String { "\(Self.format(start))–\(Self.format(end))" }

    static func format(_ minute: Int) -> String {
        var components = DateComponents()
        components.hour = (minute / 60) % 24
        components.minute = minute % 60
        let date = Calendar.current.date(from: components) ?? .now
        return date.formatted(date: .omitted, time: .shortened)
    }
}

/// Where a goal stands right now for its owner.
enum GoalStatus: Sendable, Hashable {
    case sealed(CheckIn)
    case open(closesInMinutes: Int)
    case upcoming(opensAt: Int)
    case missed
    case anytime

    var canCapture: Bool {
        switch self {
        case .open, .anytime: true
        default: false
        }
    }
}

enum GoalClock {
    /// Minutes since midnight in the goal's own time zone.
    static func minuteOfDay(_ date: Date = .now, in zone: TimeZone) -> Int {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        let parts = calendar.dateComponents([.hour, .minute], from: date)
        return (parts.hour ?? 0) * 60 + (parts.minute ?? 0)
    }

    /// "yyyy-MM-dd" in the given zone. Matches the server's `local_day`.
    static func dayString(_ date: Date = .now, in zone: TimeZone) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    }

    static func status(for goal: Goal, checkIns: [CheckIn], now: Date = .now) -> GoalStatus {
        let today = dayString(now, in: goal.timeZone)
        if let sealed = checkIns.first(where: { $0.goalID == goal.id && $0.localDay == today }) {
            return .sealed(sealed)
        }
        guard let window = goal.window else { return .anytime }
        let minute = minuteOfDay(now, in: goal.timeZone)
        if window.contains(minute: minute) { return .open(closesInMinutes: window.end - minute) }
        if minute < window.start { return .upcoming(opensAt: window.start) }
        return .missed
    }

    /// Check-ins for this goal since Monday, in the goal's time zone.
    static func countThisWeek(for goal: Goal, checkIns: [CheckIn], now: Date = .now) -> Int {
        var calendar = Calendar(identifier: .iso8601)
        calendar.timeZone = goal.timeZone
        guard let weekStart = calendar.dateInterval(of: .weekOfYear, for: now)?.start else { return 0 }
        let first = dayString(weekStart, in: goal.timeZone)
        return checkIns.filter { $0.goalID == goal.id && $0.localDay >= first }.count
    }
}
