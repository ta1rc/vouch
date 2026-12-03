#if DEBUG
import Foundation
import UIKit

/// In-memory backend used when no Supabase project is configured (debug builds only).
/// Lets the whole app be explored in the simulator with a seeded circle of friends.
/// Join with code SUNRISE to land in the seeded circle.
actor DemoBackend: Backend {
    nonisolated let isDemo = true

    static let demoCode = "SUNRISE"

    private let meID = UUID()
    private var signedIn = false
    private var profiles: [UUID: Profile] = [:]
    private var circles: [FriendCircle] = []
    private var memberships: [UUID: [Member]] = [:]
    private var goals: [Goal] = []
    private var checkIns: [CheckIn] = []
    private var reactions: [Reaction] = []
    private var nudges: [Nudge] = []
    private var listeners: [UUID: AsyncStream<UUID?>.Continuation] = [:]
    private var seeded = false

    // MARK: Auth

    func currentUserID() async -> UUID? { signedIn ? meID : nil }

    nonisolated func authChanges() -> AsyncStream<UUID?> {
        AsyncStream { continuation in
            let token = UUID()
            Task { await self.addListener(token, continuation) }
            continuation.onTermination = { _ in Task { await self.removeListener(token) } }
        }
    }

    func signInWithApple(idToken: String, nonce: String) async throws { await signIn() }
    func sendEmailCode(to email: String) async throws { try await Task.sleep(for: .milliseconds(400)) }
    func verifyEmailCode(email: String, code: String) async throws { await signIn() }
    func signUp(email: String, password: String) async throws { await signIn() }
    func signIn(email: String, password: String) async throws { await signIn() }

    func signOut() async throws {
        signedIn = false
        broadcast(nil)
    }

    func deleteAccount() async throws {
        for id in memberships.keys { memberships[id]?.removeAll { $0.userID == meID } }
        goals.removeAll { $0.userID == meID }
        checkIns.removeAll { $0.userID == meID }
        profiles[meID] = Profile(id: meID, displayName: "", avatarPath: nil)
        try await signOut()
    }

    // MARK: Profile

    func myProfile() async throws -> Profile { profiles[meID]! }

    func updateDisplayName(_ name: String) async throws -> Profile {
        profiles[meID]?.displayName = name
        for (circleID, members) in memberships {
            memberships[circleID] = members.map { member in
                guard member.userID == meID else { return member }
                return Member(userID: meID, role: member.role, profile: profiles[meID]!)
            }
        }
        return profiles[meID]!
    }

    // MARK: Circles

    func myCircles() async throws -> [FriendCircle] {
        circles.filter { circle in memberships[circle.id, default: []].contains { $0.userID == meID } }
    }

    func createCircle(named name: String) async throws -> FriendCircle {
        let circle = FriendCircle(id: UUID(), name: name, inviteCode: randomCode(), createdBy: meID)
        circles.append(circle)
        memberships[circle.id] = [Member(userID: meID, role: "owner", profile: profiles[meID]!)]
        return circle
    }

    func joinCircle(code: String) async throws -> FriendCircle {
        try await Task.sleep(for: .milliseconds(300))
        guard let circle = circles.first(where: { $0.inviteCode == code.uppercased() }) else {
            throw AppError.invalidInviteCode
        }
        if !memberships[circle.id, default: []].contains(where: { $0.userID == meID }) {
            memberships[circle.id, default: []].append(Member(userID: meID, role: "member", profile: profiles[meID]!))
        }
        return circle
    }

    func leaveCircle(_ circleID: UUID) async throws {
        memberships[circleID]?.removeAll { $0.userID == meID }
        goals.removeAll { $0.circleID == circleID && $0.userID == meID }
    }

    func snapshot(of circleID: UUID) async throws -> CircleSnapshot {
        guard let circle = circles.first(where: { $0.id == circleID }) else { throw AppError.invalidInviteCode }
        let circleCheckIns = checkIns.filter { $0.circleID == circleID }.sorted { $0.capturedAt > $1.capturedAt }
        let ids = Set(circleCheckIns.map(\.id))
        return CircleSnapshot(
            circle: circle,
            members: memberships[circleID, default: []],
            goals: goals.filter { $0.circleID == circleID },
            checkIns: circleCheckIns,
            reactions: reactions.filter { ids.contains($0.checkInID) },
            nudgesReceived: nudges.filter { $0.circleID == circleID && $0.toUser == meID }
        )
    }

    // MARK: Goals and proof

    func createGoal(_ draft: GoalDraft) async throws -> Goal {
        let goal = Goal(
            id: UUID(), userID: meID, circleID: draft.circleID, title: draft.title,
            category: draft.category, cadence: draft.cadence, timesPerWeek: draft.timesPerWeek,
            windowStart: draft.windowStart, windowEnd: draft.windowEnd,
            timezone: draft.timezone, targetDate: draft.targetDate
        )
        goals.append(goal)
        return goal
    }

    func archiveGoal(_ goalID: UUID) async throws { goals.removeAll { $0.id == goalID } }

    func submitProof(for goal: Goal, jpeg: Data) async throws -> CheckIn {
        try await Task.sleep(for: .milliseconds(700))
        if case .missed = GoalClock.status(for: goal, checkIns: checkIns) { throw AppError.outsideWindow }
        let url = Self.photoDirectory.appending(path: "\(UUID().uuidString).jpg")
        try jpeg.write(to: url)
        let checkIn = CheckIn(
            id: UUID(), goalID: goal.id, userID: meID, circleID: goal.circleID,
            photoPath: url.path(), note: nil, capturedAt: .now,
            localDay: GoalClock.dayString(in: goal.timeZone)
        )
        checkIns.insert(checkIn, at: 0)
        return checkIn
    }

    func photoURL(for path: String) async throws -> URL { URL(filePath: path) }

    // MARK: Social

    func setReaction(_ kind: ReactionKind?, on checkInID: UUID) async throws {
        reactions.removeAll { $0.checkInID == checkInID && $0.userID == meID }
        if let kind { reactions.append(Reaction(checkInID: checkInID, userID: meID, kind: kind)) }
    }

    func nudge(_ userID: UUID, in circleID: UUID) async throws {
        try await Task.sleep(for: .milliseconds(250))
    }

    // MARK: Seeding

    private func signIn() async {
        if !seeded { seed() }
        signedIn = true
        broadcast(meID)
    }

    private func addListener(_ token: UUID, _ continuation: AsyncStream<UUID?>.Continuation) {
        listeners[token] = continuation
        continuation.yield(signedIn ? meID : nil)
    }

    private func removeListener(_ token: UUID) { listeners[token] = nil }

    private func broadcast(_ id: UUID?) {
        for continuation in listeners.values { continuation.yield(id) }
    }

    private func randomCode() -> String {
        String((0..<6).map { _ in "ABCDEFGHJKMNPQRSTUVWXYZ23456789".randomElement()! })
    }

    private static var photoDirectory: URL {
        let url = FileManager.default.temporaryDirectory.appending(path: "demo-proofs", directoryHint: .isDirectory)
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        return url
    }

    private func seed() {
        seeded = true
        profiles[meID] = Profile(id: meID, displayName: "", avatarPath: nil)

        let circleID = UUID()
        let friends = ["Rohan Mehta", "Meera Iyer", "Kabir Shah", "Sana Kapoor", "Dev Rao", "Priya Nair"]
            .map { Profile(id: UUID(), displayName: $0, avatarPath: nil) }
        for friend in friends { profiles[friend.id] = friend }

        circles = [FriendCircle(id: circleID, name: "The 5am Club", inviteCode: Self.demoCode, createdBy: friends[0].id)]
        memberships[circleID] = friends.enumerated().map { index, profile in
            Member(userID: profile.id, role: index == 0 ? "owner" : "member", profile: profile)
        }

        let zone = TimeZone.current
        let now = GoalClock.minuteOfDay(in: zone)
        let plans: [(Int, String, GoalCategory, Int?)] = [
            (0, "Run 5k before work", .run, -120),
            (1, "Read 20 pages", .read, -200),
            (2, "Gym, push day", .gym, -60),
            (3, "Ten minutes of stillness", .mind, -30),
            (4, "Two hours of deep work", .study, 60),
            (5, "No sugar today", .food, nil),
            (0, "Lights out by 11", .sleep, 300),
        ]
        let today = GoalClock.dayString(in: zone)
        for (index, plan) in plans.enumerated() {
            let owner = friends[plan.0]
            let start = plan.3.map { max(0, min(1380, now + $0)) }
            let goal = Goal(
                id: UUID(), userID: owner.id, circleID: circleID, title: plan.1, category: plan.2,
                cadence: .daily, timesPerWeek: nil, windowStart: start,
                windowEnd: start.map { min(1440, $0 + 90) }, timezone: zone.identifier, targetDate: nil
            )
            goals.append(goal)

            // The first four friends have already shown up today.
            guard index < 4 else { continue }
            let url = Self.photoDirectory.appending(path: "seed-\(index).jpg")
            try? DemoPhotoRenderer.render(category: plan.2, seed: index).write(to: url)
            let checkIn = CheckIn(
                id: UUID(), goalID: goal.id, userID: owner.id, circleID: circleID,
                photoPath: url.path(), note: index == 0 ? "Legs are gone. Worth it." : nil,
                capturedAt: .now.addingTimeInterval(TimeInterval(-(index + 1) * 47 * 60)),
                localDay: today
            )
            checkIns.append(checkIn)
            reactions.append(Reaction(checkInID: checkIn.id, userID: friends[(index + 1) % friends.count].id, kind: .respect))
        }

        nudges = [Nudge(id: UUID(), circleID: circleID, fromUser: friends[0].id, toUser: meID, createdAt: .now.addingTimeInterval(-25 * 60))]
    }
}

/// Stand-in "photos" for seeded friends, so the feed looks alive in demo mode.
enum DemoPhotoRenderer {
    static func render(category: GoalCategory, seed: Int) -> Data {
        let size = CGSize(width: 900, height: 1200)
        let palettes: [(UIColor, UIColor)] = [
            (UIColor(red: 0.84, green: 0.89, blue: 0.86, alpha: 1), UIColor(red: 0.42, green: 0.55, blue: 0.43, alpha: 1)),
            (UIColor(red: 0.95, green: 0.88, blue: 0.78, alpha: 1), UIColor(red: 0.72, green: 0.52, blue: 0.36, alpha: 1)),
            (UIColor(red: 0.86, green: 0.87, blue: 0.92, alpha: 1), UIColor(red: 0.42, green: 0.45, blue: 0.58, alpha: 1)),
            (UIColor(red: 0.93, green: 0.91, blue: 0.84, alpha: 1), UIColor(red: 0.55, green: 0.52, blue: 0.38, alpha: 1)),
        ]
        let (light, dark) = palettes[seed % palettes.count]
        let image = UIGraphicsImageRenderer(size: size).image { context in
            light.setFill()
            context.fill(CGRect(origin: .zero, size: size))
            dark.withAlphaComponent(0.85).setFill()
            context.cgContext.fillEllipse(in: CGRect(x: -200, y: 760, width: 1300, height: 900))
            let config = UIImage.SymbolConfiguration(pointSize: 220, weight: .light)
            if let symbol = UIImage(systemName: category.symbol, withConfiguration: config)?
                .withTintColor(dark, renderingMode: .alwaysOriginal) {
                symbol.draw(at: CGPoint(x: (size.width - symbol.size.width) / 2, y: 380))
            }
        }
        return image.jpegData(compressionQuality: 0.8) ?? Data()
    }
}
#endif
