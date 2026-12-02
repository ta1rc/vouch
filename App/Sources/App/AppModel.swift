import Foundation
import Observation

/// App-wide session state: who is signed in, their profile, and their circles.
@MainActor
@Observable
final class AppModel {
    enum Phase: Equatable {
        case launching
        case signedOut
        case onboarding
        case ready
        case failed(String)
    }

    let backend: any Backend
    /// The selected circle's live data, shared by the main tabs.
    let circleStore: CircleStore
    private(set) var phase: Phase = .launching
    private(set) var userID: UUID?
    private(set) var profile: Profile?
    private(set) var circles: [FriendCircle] = []

    var selectedCircleID: UUID? {
        didSet { UserDefaults.standard.set(selectedCircleID?.uuidString, forKey: Self.selectedCircleKey) }
    }

    var selectedCircle: FriendCircle? {
        circles.first { $0.id == selectedCircleID } ?? circles.first
    }

    @ObservationIgnored private var authTask: Task<Void, Never>?
    private static let selectedCircleKey = "selectedCircleID"

    init(backend: any Backend) {
        self.backend = backend
        circleStore = CircleStore(backend: backend)
        selectedCircleID = UserDefaults.standard.string(forKey: Self.selectedCircleKey).flatMap(UUID.init)
    }

    func start() {
        guard authTask == nil else { return }
        authTask = Task { [weak self] in
            guard let stream = self?.backend.authChanges() else { return }
            for await id in stream {
                await self?.handleAuthChange(id)
            }
        }
    }

    private func handleAuthChange(_ id: UUID?) async {
        guard let id else {
            userID = nil
            profile = nil
            circles = []
            circleStore.reset()
            phase = .signedOut
            return
        }
        // Token refreshes re-announce the same user; don't interrupt what they're doing.
        if id == userID, phase != .launching, !isFailed { return }
        userID = id
        await loadAccount()
    }

    private var isFailed: Bool {
        if case .failed = phase { return true }
        return false
    }

    func loadAccount() async {
        do {
            async let profileRequest = backend.myProfile()
            async let circlesRequest = backend.myCircles()
            let (profile, circles) = try await (profileRequest, circlesRequest)
            self.profile = profile
            self.circles = circles
            if profile.displayName.isEmpty || circles.isEmpty {
                phase = .onboarding
            } else {
                phase = .ready
            }
        } catch {
            phase = .failed(AppError.from(error).localizedDescription)
        }
    }

    // MARK: Account actions

    func updateName(_ name: String) async throws {
        profile = try await backend.updateDisplayName(name.trimmingCharacters(in: .whitespacesAndNewlines))
    }

    @discardableResult
    func createCircle(named name: String) async throws -> FriendCircle {
        let circle = try await backend.createCircle(named: name.trimmingCharacters(in: .whitespacesAndNewlines))
        circles.append(circle)
        selectedCircleID = circle.id
        return circle
    }

    @discardableResult
    func joinCircle(code: String) async throws -> FriendCircle {
        let circle = try await backend.joinCircle(code: code.trimmingCharacters(in: .whitespacesAndNewlines))
        if !circles.contains(where: { $0.id == circle.id }) { circles.append(circle) }
        selectedCircleID = circle.id
        return circle
    }

    func leaveCircle(_ circle: FriendCircle) async throws {
        try await backend.leaveCircle(circle.id)
        circles.removeAll { $0.id == circle.id }
        if circles.isEmpty { phase = .onboarding }
    }

    func finishOnboarding() {
        phase = .ready
    }

    func signOut() async {
        try? await backend.signOut()
    }

    func deleteAccount() async throws {
        try await backend.deleteAccount()
    }
}
