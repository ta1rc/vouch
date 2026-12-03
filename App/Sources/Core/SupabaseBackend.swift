import Foundation
import Supabase

/// Production backend. All authorization is enforced server-side by row level security
/// (see supabase/migrations); this client only shapes requests.
final class SupabaseBackend: Backend {
    let isDemo = false

    private let client: SupabaseClient
    private let urlCache = SignedURLCache()
    private static let proofBucket = "proofs"
    private static let signedURLLifetime = 60 * 60

    init(url: URL, anonKey: String) {
        client = SupabaseClient(supabaseURL: url, supabaseKey: anonKey)
    }

    // MARK: Auth

    func currentUserID() async -> UUID? {
        try? await client.auth.session.user.id
    }

    func authChanges() -> AsyncStream<UUID?> {
        let changes = client.auth.authStateChanges
        return AsyncStream { continuation in
            let task = Task {
                for await change in changes {
                    switch change.event {
                    case .initialSession, .signedIn, .signedOut, .userDeleted:
                        continuation.yield(change.session?.user.id)
                    default:
                        continue
                    }
                }
                continuation.finish()
            }
            continuation.onTermination = { _ in task.cancel() }
        }
    }

    func signInWithApple(idToken: String, nonce: String) async throws {
        _ = try await client.auth.signInWithIdToken(
            credentials: OpenIDConnectCredentials(provider: .apple, idToken: idToken, nonce: nonce)
        )
    }

    func sendEmailCode(to email: String) async throws {
        try await client.auth.signInWithOTP(email: email)
    }

    func verifyEmailCode(email: String, code: String) async throws {
        _ = try await client.auth.verifyOTP(email: email, token: code, type: .email)
    }

    func signUp(email: String, password: String) async throws {
        let response = try await client.auth.signUp(email: email, password: password)
        // With email confirmation on, no session exists until the link is tapped.
        if response.session == nil { throw AppError.confirmEmail }
    }

    func signIn(email: String, password: String) async throws {
        _ = try await client.auth.signIn(email: email, password: password)
    }

    func signOut() async throws {
        try await client.auth.signOut()
        await urlCache.removeAll()
    }

    func deleteAccount() async throws {
        try await client.rpc("delete_my_account").execute()
        try? await client.auth.signOut()
        await urlCache.removeAll()
    }

    // MARK: Profile

    func myProfile() async throws -> Profile {
        let id = try await requireUserID()
        return try await client.from("profiles").select().eq("id", value: id).single().execute().value
    }

    func updateDisplayName(_ name: String) async throws -> Profile {
        let id = try await requireUserID()
        return try await client.from("profiles")
            .update(["display_name": name])
            .eq("id", value: id)
            .select()
            .single()
            .execute()
            .value
    }

    // MARK: Circles

    func myCircles() async throws -> [FriendCircle] {
        try await client.from("circles").select().order("created_at").execute().value
    }

    func createCircle(named name: String) async throws -> FriendCircle {
        try await client.rpc("create_circle", params: ["circle_name": name]).execute().value
    }

    func joinCircle(code: String) async throws -> FriendCircle {
        try await client.rpc("join_circle", params: ["code": code]).execute().value
    }

    func leaveCircle(_ circleID: UUID) async throws {
        let id = try await requireUserID()
        try await client.from("circle_members")
            .delete()
            .eq("circle_id", value: circleID)
            .eq("user_id", value: id)
            .execute()
    }

    func snapshot(of circleID: UUID) async throws -> CircleSnapshot {
        let me = try await requireUserID()
        let since = Date.now.addingTimeInterval(-8 * 24 * 60 * 60)

        async let circle: FriendCircle = client.from("circles")
            .select().eq("id", value: circleID).single().execute().value
        async let members: [Member] = client.from("circle_members")
            .select("user_id, role, profile:profiles(id, display_name, avatar_path)")
            .eq("circle_id", value: circleID)
            .order("joined_at")
            .execute().value
        async let goals: [Goal] = client.from("goals")
            .select()
            .eq("circle_id", value: circleID)
            .is("archived_at", value: nil)
            .order("created_at")
            .execute().value
        async let checkIns: [CheckIn] = client.from("check_ins")
            .select()
            .eq("circle_id", value: circleID)
            .gte("captured_at", value: since)
            .order("captured_at", ascending: false)
            .execute().value
        async let nudges: [Nudge] = client.from("nudges")
            .select()
            .eq("circle_id", value: circleID)
            .eq("to_user", value: me)
            .gte("created_at", value: Date.now.addingTimeInterval(-20 * 60 * 60))
            .order("created_at", ascending: false)
            .execute().value

        let loadedCheckIns = try await checkIns
        var reactions: [Reaction] = []
        if !loadedCheckIns.isEmpty {
            reactions = try await client.from("reactions")
                .select("check_in_id, user_id, kind")
                .in("check_in_id", values: loadedCheckIns.map(\.id))
                .execute().value
        }

        return try await CircleSnapshot(
            circle: circle,
            members: members,
            goals: goals,
            checkIns: loadedCheckIns,
            reactions: reactions,
            nudgesReceived: nudges
        )
    }

    // MARK: Goals and proof

    func createGoal(_ draft: GoalDraft) async throws -> Goal {
        try await client.from("goals").insert(draft).select().single().execute().value
    }

    func archiveGoal(_ goalID: UUID) async throws {
        try await client.from("goals")
            .update(["archived_at": Date.now])
            .eq("id", value: goalID)
            .execute()
    }

    func submitProof(for goal: Goal, jpeg: Data) async throws -> CheckIn {
        // Path layout is enforced by storage policies and the check-in trigger.
        let path = "\(goal.circleID.uuidString.lowercased())/\(goal.userID.uuidString.lowercased())/\(UUID().uuidString.lowercased()).jpg"
        try await client.storage.from(Self.proofBucket).upload(
            path,
            data: jpeg,
            options: FileOptions(cacheControl: "31536000", contentType: "image/jpeg")
        )

        struct NewCheckIn: Encodable {
            let goal_id: UUID
            let photo_path: String
        }

        do {
            return try await client.from("check_ins")
                .insert(NewCheckIn(goal_id: goal.id, photo_path: path))
                .select()
                .single()
                .execute()
                .value
        } catch {
            // Don't leave orphaned photos behind when the server rejects the proof.
            _ = try? await client.storage.from(Self.proofBucket).remove(paths: [path])
            throw error
        }
    }

    func photoURL(for path: String) async throws -> URL {
        if let cached = await urlCache.url(for: path) { return cached }
        let url = try await client.storage.from(Self.proofBucket)
            .createSignedURL(path: path, expiresIn: Self.signedURLLifetime)
        await urlCache.store(url, for: path, lifetime: TimeInterval(Self.signedURLLifetime))
        return url
    }

    // MARK: Social

    func setReaction(_ kind: ReactionKind?, on checkInID: UUID) async throws {
        let me = try await requireUserID()
        if let kind {
            try await client.from("reactions")
                .upsert(Reaction(checkInID: checkInID, userID: me, kind: kind))
                .execute()
        } else {
            try await client.from("reactions")
                .delete()
                .eq("check_in_id", value: checkInID)
                .eq("user_id", value: me)
                .execute()
        }
    }

    func nudge(_ userID: UUID, in circleID: UUID) async throws {
        struct NewNudge: Encodable {
            let circle_id: UUID
            let from_user: UUID
            let to_user: UUID
        }
        let me = try await requireUserID()
        try await client.from("nudges")
            .insert(NewNudge(circle_id: circleID, from_user: me, to_user: userID))
            .execute()
    }

    // MARK: Helpers

    private func requireUserID() async throws -> UUID {
        try await client.auth.session.user.id
    }
}

/// Signed photo URLs are reused until shortly before they expire.
actor SignedURLCache {
    private var entries: [String: (url: URL, expires: Date)] = [:]

    func url(for path: String) -> URL? {
        guard let entry = entries[path], entry.expires > .now else { return nil }
        return entry.url
    }

    func store(_ url: URL, for path: String, lifetime: TimeInterval) {
        entries[path] = (url, .now.addingTimeInterval(lifetime * 0.9))
    }

    func removeAll() { entries.removeAll() }
}
