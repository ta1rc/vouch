import Foundation

/// Errors shown to people. Copy follows the app's voice: honest, never cruel.
enum AppError: LocalizedError, Equatable {
    case outsideWindow
    case circleFull
    case invalidInviteCode
    case alreadyNudged
    case nudgeLimit
    case cameraUnavailable
    case cameraDenied
    case notConfigured
    case network
    case wrongCredentials
    case accountExists
    case weakPassword
    case confirmEmail
    case unknown(String)

    var errorDescription: String? {
        switch self {
        case .outsideWindow: "This window has closed. Tomorrow's is still yours."
        case .circleFull: "That circle is full. Fifteen is the limit, by design."
        case .invalidInviteCode: "That code didn't match a circle. Check it with your friend."
        case .alreadyNudged: "You've already nudged them today. Give them a chance."
        case .nudgeLimit: "That's enough nudges for today."
        case .cameraUnavailable: "The camera isn't available on this device."
        case .cameraDenied: "Proof needs the camera. You can allow it in Settings."
        case .notConfigured: "The app isn't connected to its server yet."
        case .network: "Couldn't reach the server. Check your connection and try again."
        case .wrongCredentials: "That email and password don't match."
        case .accountExists: "There's already an account with this email. Sign in instead."
        case .weakPassword: "Use at least 8 characters for your password."
        case .confirmEmail: "Check your inbox to confirm your email, then sign in."
        case .unknown(let message): message
        }
    }

    /// Maps server and transport errors to something a person can act on.
    static func from(_ error: Error) -> AppError {
        if let appError = error as? AppError { return appError }
        let text = String(describing: error)
        let known: [(String, AppError)] = [
            ("outside_window", .outsideWindow),
            ("circle_full", .circleFull),
            ("invalid_code", .invalidInviteCode),
            ("already_nudged", .alreadyNudged),
            ("nudge_limit", .nudgeLimit),
            ("invalid_credentials", .wrongCredentials),
            ("Invalid login credentials", .wrongCredentials),
            ("user_already_exists", .accountExists),
            ("User already registered", .accountExists),
            ("weak_password", .weakPassword),
        ]
        if let match = known.first(where: { text.contains($0.0) }) { return match.1 }
        if error is URLError { return .network }
        return .unknown("Something went wrong. Please try again.")
    }
}
