import SwiftUI

// MARK: Buttons

struct PrimaryButtonStyle: ButtonStyle {
    var tint: Color = Palette.ink

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(.body, weight: .semibold))
            .foregroundStyle(Palette.paper)
            .frame(maxWidth: .infinity, minHeight: 54)
            .background(tint, in: Capsule())
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.spring(response: 0.25, dampingFraction: 0.7), value: configuration.isPressed)
    }
}

struct QuietButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(.body, weight: .medium))
            .foregroundStyle(Palette.ink)
            .frame(maxWidth: .infinity, minHeight: 54)
            .background(Palette.card, in: Capsule())
            .overlay(Capsule().strokeBorder(Palette.line))
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.spring(response: 0.25, dampingFraction: 0.7), value: configuration.isPressed)
    }
}

/// Wraps an async action with a busy state so buttons can't be double-tapped.
struct AsyncButton<Label: View>: View {
    let action: () async -> Void
    @ViewBuilder let label: () -> Label
    @State private var isRunning = false

    var body: some View {
        Button {
            guard !isRunning else { return }
            isRunning = true
            Task {
                await action()
                isRunning = false
            }
        } label: {
            ZStack {
                label().opacity(isRunning ? 0 : 1)
                if isRunning { ProgressView().tint(Palette.paper) }
            }
        }
        .disabled(isRunning)
    }
}

// MARK: Faces

struct Avatar: View {
    let profile: Profile
    var size: CGFloat = 40
    var showedUp: Bool? = nil

    var body: some View {
        Text(profile.initial)
            .font(.system(size: size * 0.4, weight: .medium, design: .serif))
            .foregroundStyle(Palette.ink)
            .frame(width: size, height: size)
            .background(Self.tint(for: profile.id), in: .circle)
            .overlay {
                switch showedUp {
                case true?:
                    SwiftUI.Circle().strokeBorder(Palette.moss, lineWidth: max(2, size * 0.06))
                case false?:
                    SwiftUI.Circle().strokeBorder(Palette.inkSoft.opacity(0.35), style: StrokeStyle(lineWidth: 1.2, dash: [3, 3]))
                case nil:
                    EmptyView()
                }
            }
            .accessibilityLabel(profile.displayName)
    }

    /// Each friend keeps a stable, soft colour.
    static func tint(for id: UUID) -> Color {
        let tints = [0xE6D8C3, 0xD5E2D0, 0xDCE3EA, 0xEAD6CC, 0xE4E0CB, 0xD9D3E4].map { Color(hex: UInt32($0)) }
        let index = Int(id.uuid.15) % tints.count
        return tints[index]
    }
}

struct FacePile: View {
    let profiles: [Profile]
    var size: CGFloat = 26
    var limit = 4

    var body: some View {
        HStack(spacing: -size * 0.3) {
            ForEach(profiles.prefix(limit)) { profile in
                Avatar(profile: profile, size: size)
                    .overlay(SwiftUI.Circle().strokeBorder(Palette.card, lineWidth: 2))
            }
        }
    }
}

// MARK: Inputs

struct SoftField: View {
    let placeholder: String
    @Binding var text: String

    var body: some View {
        TextField(placeholder, text: $text)
            .font(Typeface.display(24))
            .foregroundStyle(Palette.ink)
            .padding(.horizontal, 20)
            .frame(minHeight: 62)
            .background(Palette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Palette.line))
    }
}

struct ErrorNote: View {
    let message: String?

    var body: some View {
        if let message {
            Text(message)
                .font(Typeface.caption)
                .foregroundStyle(Palette.clay)
                .frame(maxWidth: .infinity, alignment: .leading)
                .transition(.opacity.combined(with: .move(edge: .top)))
        }
    }
}

struct DemoBadge: View {
    var body: some View {
        Text("Demo mode · not connected to a server")
            .font(Typeface.micro)
            .foregroundStyle(Palette.inkSoft)
            .padding(.horizontal, 10)
            .padding(.vertical, 5)
            .background(Palette.paperDeep, in: Capsule())
    }
}

extension View {
    func paperBackground() -> some View {
        background(Palette.paper.ignoresSafeArea())
    }
}
