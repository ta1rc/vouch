import SwiftUI
import UIKit

/// Light, organic palette: paper, moss, soft sky and sun. One place to tune the whole app.
enum Palette {
    static let paper = Color(hex: 0xF7F3EA)
    static let paperDeep = Color(hex: 0xEFE8DA)
    static let card = Color(hex: 0xFFFCF6)
    static let ink = Color(hex: 0x1F2A1D)
    static let inkSoft = Color(hex: 0x5A6353)
    static let line = Color(hex: 0xE2DACB)
    static let moss = Color(hex: 0x3E6142)
    static let mossSoft = Color(hex: 0xDCE6D5)
    static let sun = Color(hex: 0xE2A45C)
    static let sky = Color(hex: 0xD9E6E3)
    static let clay = Color(hex: 0xB86A4B)
}

enum Typeface {
    /// Display type uses Apple's New York serif for warmth.
    static func display(_ size: CGFloat, weight: Font.Weight = .regular) -> Font {
        .system(size: size, weight: weight, design: .serif)
    }

    static let title = display(28)
    static let headline = Font.system(.headline, design: .default)
    static let body = Font.system(.body)
    static let caption = Font.system(.footnote)
    static let micro = Font.system(size: 12, weight: .medium)
}

extension Color {
    init(hex: UInt32) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }
}

/// Haptics give each action a physical feel.
@MainActor
enum Haptics {
    static func tap() { UIImpactFeedbackGenerator(style: .light).impactOccurred() }
    static func press() { UIImpactFeedbackGenerator(style: .medium).impactOccurred() }
    static func seal() {
        UIImpactFeedbackGenerator(style: .heavy).impactOccurred(intensity: 1)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.12) {
            UINotificationFeedbackGenerator().notificationOccurred(.success)
        }
    }
    static func warn() { UINotificationFeedbackGenerator().notificationOccurred(.warning) }
}
