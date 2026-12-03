import Foundation
import Testing
@testable import Accountability

struct ModelDecodingTests {
    private let decoder: JSONDecoder = {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        return decoder
    }()

    @Test func decodesGoalFromServerRow() throws {
        let json = """
        {"id":"7B6F0E54-3D1A-4C3B-9E45-1A2B3C4D5E6F","user_id":"0F1E2D3C-4B5A-6978-8796-A5B4C3D2E1F0",
         "circle_id":"11111111-2222-3333-4444-555555555555","title":"Read 20 pages","category":"read",
         "cadence":"weekly","times_per_week":3,"window_start":1260,"window_end":1320,
         "timezone":"Asia/Kolkata","target_date":null,"archived_at":null,"created_at":"2026-12-02T00:00:00Z"}
        """
        let goal = try decoder.decode(Goal.self, from: Data(json.utf8))
        #expect(goal.category == .read)
        #expect(goal.cadence == .weekly)
        #expect(goal.timesPerWeek == 3)
        #expect(goal.window == DayWindow(start: 1260, end: 1320))
        #expect(goal.timeZone.identifier == "Asia/Kolkata")
    }

    @Test func decodesCheckInWithLocalDayAsString() throws {
        let json = """
        {"id":"7B6F0E54-3D1A-4C3B-9E45-1A2B3C4D5E6F","goal_id":"0F1E2D3C-4B5A-6978-8796-A5B4C3D2E1F0",
         "user_id":"11111111-2222-3333-4444-555555555555","circle_id":"11111111-2222-3333-4444-555555555556",
         "photo_path":"c/u/p.jpg","note":null,"captured_at":"2026-12-02T00:42:00Z","local_day":"2026-12-02"}
        """
        let checkIn = try decoder.decode(CheckIn.self, from: Data(json.utf8))
        #expect(checkIn.localDay == "2026-12-02")
        #expect(checkIn.photoPath == "c/u/p.jpg")
        #expect(checkIn.note == nil)
    }

    @Test func decodesMemberWithEmbeddedProfile() throws {
        let json = """
        {"user_id":"11111111-2222-3333-4444-555555555555","role":"owner",
         "profile":{"id":"11111111-2222-3333-4444-555555555555","display_name":"Meera Iyer","avatar_path":null}}
        """
        let member = try decoder.decode(Member.self, from: Data(json.utf8))
        #expect(member.profile.firstName == "Meera")
        #expect(member.profile.initial == "M")
        #expect(member.id == member.profile.id)
    }

    @Test func reactionKindUsesServerSpelling() throws {
        let data = try JSONEncoder().encode(ReactionKind.keepGoing)
        #expect(String(data: data, encoding: .utf8) == "\"keep_going\"")
    }

    @Test func emptyNameHasPlaceholderInitial() {
        let profile = Profile(id: UUID(), displayName: "", avatarPath: nil)
        #expect(profile.initial == "·")
        #expect(profile.firstName == "")
    }
}

struct AppErrorTests {
    private struct ServerError: Error, CustomStringConvertible {
        let description: String
    }

    @Test(arguments: [
        ("outside_window", AppError.outsideWindow),
        ("circle_full", .circleFull),
        ("invalid_code", .invalidInviteCode),
        ("already_nudged", .alreadyNudged),
        ("nudge_limit", .nudgeLimit),
    ])
    func mapsServerCodes(code: String, expected: AppError) {
        #expect(AppError.from(ServerError(description: "PostgrestError(message: \"\(code)\")")) == expected)
    }

    @Test func mapsNetworkErrors() {
        #expect(AppError.from(URLError(.notConnectedToInternet)) == .network)
    }

    @Test func passesAppErrorsThrough() {
        #expect(AppError.from(AppError.cameraDenied) == .cameraDenied)
    }

    @Test func unknownErrorsGetAGenericMessage() {
        let error = AppError.from(ServerError(description: "boom"))
        #expect(error.errorDescription == "Something went wrong. Please try again.")
    }

    @Test func everyCaseHasCopy() {
        let cases: [AppError] = [
            .outsideWindow, .circleFull, .invalidInviteCode, .alreadyNudged, .nudgeLimit,
            .cameraUnavailable, .cameraDenied, .notConfigured, .network,
            .wrongCredentials, .accountExists, .weakPassword, .confirmEmail,
        ]
        for error in cases {
            #expect(!(error.errorDescription ?? "").isEmpty)
        }
    }
}

@MainActor
struct SignInCryptoTests {
    @Test func sha256MatchesKnownVector() {
        #expect(SignInView.sha256("abc") == "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    }

    @Test func nonceHasRequestedLengthAndIsRandom() {
        let a = SignInView.randomNonce()
        let b = SignInView.randomNonce()
        #expect(a.count == 32)
        #expect(a != b)
    }
}
