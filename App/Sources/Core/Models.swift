import Foundation

struct Profile: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    var displayName: String
    var avatarPath: String?

    var firstName: String {
        displayName.split(separator: " ").first.map(String.init) ?? displayName
    }

    var initial: String {
        displayName.first.map { String($0).uppercased() } ?? "·"
    }

    enum CodingKeys: String, CodingKey {
        case id
        case displayName = "display_name"
        case avatarPath = "avatar_path"
    }
}

struct FriendCircle: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    var name: String
    let inviteCode: String
    let createdBy: UUID

    enum CodingKeys: String, CodingKey {
        case id, name
        case inviteCode = "invite_code"
        case createdBy = "created_by"
    }
}

struct Member: Codable, Sendable, Identifiable, Hashable {
    let userID: UUID
    let role: String
    let profile: Profile

    var id: UUID { userID }

    enum CodingKeys: String, CodingKey {
        case userID = "user_id"
        case role, profile
    }
}

enum GoalCategory: String, Codable, Sendable, CaseIterable, Identifiable {
    case run, gym, read, mind, study, sleep, food, other

    var id: String { rawValue }

    var label: String {
        switch self {
        case .run: "Move"
        case .gym: "Train"
        case .read: "Read"
        case .mind: "Still the mind"
        case .study: "Deep work"
        case .sleep: "Rest well"
        case .food: "Eat well"
        case .other: "Something else"
        }
    }

    var symbol: String {
        switch self {
        case .run: "figure.run"
        case .gym: "dumbbell"
        case .read: "book"
        case .mind: "leaf"
        case .study: "lamp.desk"
        case .sleep: "moon"
        case .food: "carrot"
        case .other: "sparkle"
        }
    }

    /// Past tense used in social copy: "Rohan ran today".
    var doneVerb: String {
        switch self {
        case .run: "moved"
        case .gym: "trained"
        case .read: "read"
        case .mind: "sat still"
        case .study: "did deep work"
        case .sleep: "rested"
        case .food: "ate well"
        case .other: "showed up"
        }
    }
}

enum Cadence: String, Codable, Sendable, CaseIterable, Identifiable {
    case daily, weekly, overall

    var id: String { rawValue }

    var label: String {
        switch self {
        case .daily: "Every day"
        case .weekly: "Each week"
        case .overall: "A big one"
        }
    }
}

struct Goal: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let userID: UUID
    let circleID: UUID
    var title: String
    var category: GoalCategory
    var cadence: Cadence
    var timesPerWeek: Int?
    var windowStart: Int?
    var windowEnd: Int?
    var timezone: String
    var targetDate: String?

    var window: DayWindow? {
        guard let windowStart, let windowEnd else { return nil }
        return DayWindow(start: windowStart, end: windowEnd)
    }

    var timeZone: TimeZone { TimeZone(identifier: timezone) ?? .current }

    enum CodingKeys: String, CodingKey {
        case id, title, category, cadence, timezone
        case userID = "user_id"
        case circleID = "circle_id"
        case timesPerWeek = "times_per_week"
        case windowStart = "window_start"
        case windowEnd = "window_end"
        case targetDate = "target_date"
    }
}

/// What the client sends when creating a goal. The server assigns ids.
struct GoalDraft: Codable, Sendable {
    var userID: UUID
    var circleID: UUID
    var title: String
    var category: GoalCategory
    var cadence: Cadence
    var timesPerWeek: Int?
    var windowStart: Int?
    var windowEnd: Int?
    var timezone: String
    var targetDate: String?

    enum CodingKeys: String, CodingKey {
        case title, category, cadence, timezone
        case userID = "user_id"
        case circleID = "circle_id"
        case timesPerWeek = "times_per_week"
        case windowStart = "window_start"
        case windowEnd = "window_end"
        case targetDate = "target_date"
    }
}

struct CheckIn: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let goalID: UUID
    let userID: UUID
    let circleID: UUID
    let photoPath: String
    let note: String?
    let capturedAt: Date
    let localDay: String

    enum CodingKeys: String, CodingKey {
        case id, note
        case goalID = "goal_id"
        case userID = "user_id"
        case circleID = "circle_id"
        case photoPath = "photo_path"
        case capturedAt = "captured_at"
        case localDay = "local_day"
    }
}

enum ReactionKind: String, Codable, Sendable, CaseIterable, Identifiable {
    case respect, seen
    case keepGoing = "keep_going"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .respect: "Respect"
        case .seen: "Seen"
        case .keepGoing: "Keep going"
        }
    }

    var symbol: String {
        switch self {
        case .respect: "hands.clap"
        case .seen: "eye"
        case .keepGoing: "arrow.up.forward"
        }
    }
}

struct Reaction: Codable, Sendable, Hashable {
    let checkInID: UUID
    let userID: UUID
    let kind: ReactionKind

    enum CodingKeys: String, CodingKey {
        case kind
        case checkInID = "check_in_id"
        case userID = "user_id"
    }
}

struct Nudge: Codable, Sendable, Identifiable, Hashable {
    let id: UUID
    let circleID: UUID
    let fromUser: UUID
    let toUser: UUID
    let createdAt: Date

    enum CodingKeys: String, CodingKey {
        case id
        case circleID = "circle_id"
        case fromUser = "from_user"
        case toUser = "to_user"
        case createdAt = "created_at"
    }
}

/// Everything a circle screen needs, fetched together.
struct CircleSnapshot: Sendable, Hashable {
    var circle: FriendCircle
    var members: [Member]
    var goals: [Goal]
    /// Check-ins from roughly the last week, newest first.
    var checkIns: [CheckIn]
    var reactions: [Reaction]
    /// Nudges sent to the current user recently.
    var nudgesReceived: [Nudge]
}
