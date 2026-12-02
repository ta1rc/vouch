import Foundation
import Observation

/// Loads and holds the selected circle's snapshot, shared by the Today and Circle tabs.
/// Mutations update local state optimistically so the UI responds instantly.
@MainActor
@Observable
final class CircleStore {
    private let backend: any Backend
    private(set) var snapshot: CircleSnapshot?
    private(set) var isLoading = false
    var errorMessage: String?

    init(backend: any Backend) {
        self.backend = backend
    }

    func load(_ circleID: UUID?) async {
        guard let circleID else { return }
        if snapshot?.circle.id != circleID { snapshot = nil }
        isLoading = true
        defer { isLoading = false }
        do {
            snapshot = try await backend.snapshot(of: circleID)
            errorMessage = nil
        } catch is CancellationError {
            return
        } catch {
            errorMessage = AppError.from(error).localizedDescription
        }
    }

    func reset() {
        snapshot = nil
        errorMessage = nil
    }

    // MARK: Derived

    func profile(for userID: UUID) -> Profile? {
        snapshot?.members.first { $0.userID == userID }?.profile
    }

    func goals(of userID: UUID) -> [Goal] {
        snapshot?.goals.filter { $0.userID == userID } ?? []
    }

    func goal(_ id: UUID) -> Goal? {
        snapshot?.goals.first { $0.id == id }
    }

    func status(of goal: Goal) -> GoalStatus {
        GoalClock.status(for: goal, checkIns: snapshot?.checkIns ?? [])
    }

    /// Check-ins sealed today, judged in each goal's own time zone.
    var todaysCheckIns: [CheckIn] {
        guard let snapshot else { return [] }
        return snapshot.checkIns.filter { checkIn in
            guard let goal = goal(checkIn.goalID) else { return false }
            return checkIn.localDay == GoalClock.dayString(in: goal.timeZone)
        }
    }

    func showedUpToday(_ userID: UUID) -> Bool {
        todaysCheckIns.contains { $0.userID == userID }
    }

    func friends(excluding userID: UUID?) -> [Member] {
        snapshot?.members.filter { $0.userID != userID } ?? []
    }

    /// Friends who sealed a goal of the same kind today, for "Meera moved too".
    func companions(for goal: Goal) -> [Profile] {
        let userIDs = todaysCheckIns
            .filter { $0.userID != goal.userID && self.goal($0.goalID)?.category == goal.category }
            .map(\.userID)
        return Array(Set(userIDs)).compactMap(profile(for:)).sorted { $0.displayName < $1.displayName }
    }

    func reactions(on checkInID: UUID) -> [Reaction] {
        snapshot?.reactions.filter { $0.checkInID == checkInID } ?? []
    }

    // MARK: Mutations

    func didCreate(_ goal: Goal) {
        snapshot?.goals.append(goal)
    }

    func didSeal(_ checkIn: CheckIn) {
        snapshot?.checkIns.insert(checkIn, at: 0)
    }

    func archive(_ goal: Goal) async {
        let previous = snapshot?.goals
        snapshot?.goals.removeAll { $0.id == goal.id }
        do {
            try await backend.archiveGoal(goal.id)
        } catch {
            snapshot?.goals = previous ?? []
            errorMessage = AppError.from(error).localizedDescription
        }
    }

    func setReaction(_ kind: ReactionKind?, on checkIn: CheckIn, by userID: UUID) async {
        let previous = snapshot?.reactions
        snapshot?.reactions.removeAll { $0.checkInID == checkIn.id && $0.userID == userID }
        if let kind { snapshot?.reactions.append(Reaction(checkInID: checkIn.id, userID: userID, kind: kind)) }
        do {
            try await backend.setReaction(kind, on: checkIn.id)
        } catch {
            snapshot?.reactions = previous ?? []
            errorMessage = AppError.from(error).localizedDescription
        }
    }

    /// Returns an error message to show inline, or nil on success.
    func nudge(_ member: Member) async -> String? {
        guard let circleID = snapshot?.circle.id else { return nil }
        do {
            try await backend.nudge(member.userID, in: circleID)
            return nil
        } catch {
            return AppError.from(error).localizedDescription
        }
    }
}
