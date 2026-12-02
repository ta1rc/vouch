import Foundation

/// Build-time configuration injected from Config/*.xcconfig through Info.plist.
enum AppConfig {
    static var supabaseURL: URL? {
        guard let host = value(for: "SupabaseHost") else { return nil }
        return URL(string: "https://\(host)")
    }

    static var supabaseAnonKey: String? { value(for: "SupabaseAnonKey") }

    static var isBackendConfigured: Bool { supabaseURL != nil && supabaseAnonKey != nil }

    static var appVersion: String {
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0"
        let build = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? "0"
        return "\(version) (\(build))"
    }

    private static func value(for key: String) -> String? {
        guard let raw = Bundle.main.object(forInfoDictionaryKey: key) as? String else { return nil }
        let trimmed = raw.trimmingCharacters(in: .whitespaces)
        return trimmed.isEmpty || trimmed.hasPrefix("your-") ? nil : trimmed
    }
}
