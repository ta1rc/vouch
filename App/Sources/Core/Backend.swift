import Foundation

/// The app's only door to data. Screens depend on this protocol, never on Supabase directly,
/// so the backend can be swapped (demo mode, tests, previews) without touching UI code.
protocol Backend: Sendable {
    var isDemo: Bool { get }

    // Auth
    func currentUserID() async -> UUID?
    func authChanges() -> AsyncStream<UUID?>
    func signInWithApple(idToken: String, nonce: String) async throws
    func sendEmailCode(to email: String) async throws
    func verifyEmailCode(email: String, code: String) async throws
    func signUp(email: String, password: String) async throws
    func signIn(email: String, password: String) async throws
    func signOut() async throws
    func deleteAccount() async throws

    // Profile
    func myProfile() async throws -> Profile
    func updateDisplayName(_ name: String) async throws -> Profile

    // Circles
    func myCircles() async throws -> [FriendCircle]
    func createCircle(named name: String) async throws -> FriendCircle
    func joinCircle(code: String) async throws -> FriendCircle
    func leaveCircle(_ circleID: UUID) async throws
    func snapshot(of circleID: UUID) async throws -> CircleSnapshot

    // Goals and proof
    func createGoal(_ draft: GoalDraft) async throws -> Goal
    func archiveGoal(_ goalID: UUID) async throws
    func submitProof(for goal: Goal, jpeg: Data) async throws -> CheckIn
    func photoURL(for path: String) async throws -> URL

    // Social
    func setReaction(_ kind: ReactionKind?, on checkInID: UUID) async throws
    func nudge(_ userID: UUID, in circleID: UUID) async throws
}

enum BackendFactory {
    static func make() -> any Backend {
        if let url = AppConfig.supabaseURL, let key = AppConfig.supabaseAnonKey {
            return SupabaseBackend(url: url, anonKey: key)
        }
        #if DEBUG
        return DemoBackend()
        #else
        fatalError("Supabase is not configured. Add Config/Secrets.xcconfig before a release build.")
        #endif
    }
}
