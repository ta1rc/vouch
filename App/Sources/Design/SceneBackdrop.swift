import SwiftUI
import UIKit

/// The landscape behind each goal.
///
/// Commissioned illustrations drop in without code changes: add an image named
/// `scene-<category>` (e.g. `scene-run`) to Assets.xcassets and it replaces the
/// simple placeholder drawing below.
struct SceneBackdrop: View {
    let category: GoalCategory

    var body: some View {
        if let art = UIImage(named: "scene-\(category.rawValue)") {
            Image(uiImage: art).resizable().scaledToFill()
        } else {
            PlaceholderScene(style: .for(category))
        }
    }
}

private struct SceneStyle {
    var sky: Color
    var orb: Color
    var orbY: CGFloat
    var far: Color
    var near: Color
    var motif: Motif

    enum Motif { case path, water, tree, none }

    static func `for`(_ category: GoalCategory) -> SceneStyle {
        switch category {
        case .run:
            SceneStyle(sky: Color(hex: 0xF4E4CC), orb: Color(hex: 0xEDB073), orbY: 0.38, far: Color(hex: 0xC9D3B4), near: Color(hex: 0x8FA77F), motif: .path)
        case .gym:
            SceneStyle(sky: Color(hex: 0xF1DDD0), orb: Color(hex: 0xE39A74), orbY: 0.42, far: Color(hex: 0xC7B9AA), near: Color(hex: 0x9C8A78), motif: .none)
        case .read:
            SceneStyle(sky: Color(hex: 0xF2E6D4), orb: Color(hex: 0xE8C27E), orbY: 0.3, far: Color(hex: 0xD3D5BC), near: Color(hex: 0xA3AE8A), motif: .tree)
        case .mind:
            SceneStyle(sky: Color(hex: 0xDDE8E6), orb: Color(hex: 0xF3E3C2), orbY: 0.34, far: Color(hex: 0xB9CCC6), near: Color(hex: 0x8DAAA3), motif: .water)
        case .study:
            SceneStyle(sky: Color(hex: 0xE5E7EC), orb: Color(hex: 0xF0D9A8), orbY: 0.28, far: Color(hex: 0xC4CBD3), near: Color(hex: 0x97A3AF), motif: .tree)
        case .sleep:
            SceneStyle(sky: Color(hex: 0xDCDAE8), orb: Color(hex: 0xF5F0DC), orbY: 0.3, far: Color(hex: 0xB8B6CF), near: Color(hex: 0x8E8CAB), motif: .none)
        case .food:
            SceneStyle(sky: Color(hex: 0xEEF0DA), orb: Color(hex: 0xEEC47E), orbY: 0.36, far: Color(hex: 0xC6D6A8), near: Color(hex: 0x91AD6E), motif: .tree)
        case .other:
            SceneStyle(sky: Color(hex: 0xF0E9DC), orb: Color(hex: 0xE7B98A), orbY: 0.4, far: Color(hex: 0xCFD2BF), near: Color(hex: 0xA2AA90), motif: .none)
        }
    }
}

private struct PlaceholderScene: View {
    let style: SceneStyle

    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            ZStack {
                style.sky
                SwiftUI.Circle()
                    .fill(style.orb)
                    .frame(width: size.width * 0.22)
                    .position(x: size.width * 0.72, y: size.height * style.orbY)
                Hill(baseline: 0.62, amplitude: 0.07, phase: 0.4)
                    .fill(style.far)
                if style.motif == .water {
                    Rectangle()
                        .fill(style.sky.opacity(0.7))
                        .frame(height: size.height * 0.26)
                        .position(x: size.width / 2, y: size.height * 0.87)
                }
                Hill(baseline: 0.78, amplitude: 0.06, phase: 2.1)
                    .fill(style.near)
                    .opacity(style.motif == .water ? 0.0 : 1)
                if style.motif == .path {
                    WindingPath()
                        .stroke(style.sky.opacity(0.85), style: StrokeStyle(lineWidth: size.width * 0.035, lineCap: .round))
                }
                if style.motif == .tree {
                    Tree(color: style.near.opacity(0.95))
                        .frame(width: size.width * 0.16, height: size.height * 0.42)
                        .position(x: size.width * 0.2, y: size.height * 0.6)
                }
            }
        }
        .accessibilityHidden(true)
    }
}

private struct Hill: Shape {
    var baseline: CGFloat
    var amplitude: CGFloat
    var phase: CGFloat

    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: 0, y: rect.maxY))
        let steps = 48
        for step in 0...steps {
            let x = CGFloat(step) / CGFloat(steps)
            let wave = sin(x * .pi * 1.6 + phase) * amplitude + sin(x * .pi * 3.4 + phase * 2) * amplitude * 0.35
            path.addLine(to: CGPoint(x: rect.width * x, y: rect.height * (baseline - wave)))
        }
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
        path.closeSubpath()
        return path
    }
}

private struct WindingPath: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.width * 0.42, y: rect.maxY + 10))
        path.addCurve(
            to: CGPoint(x: rect.width * 0.6, y: rect.height * 0.7),
            control1: CGPoint(x: rect.width * 0.75, y: rect.height * 0.92),
            control2: CGPoint(x: rect.width * 0.3, y: rect.height * 0.8)
        )
        return path
    }
}

private struct Tree: View {
    let color: Color

    var body: some View {
        GeometryReader { proxy in
            let w = proxy.size.width
            let h = proxy.size.height
            ZStack {
                Capsule().fill(color.opacity(0.8)).frame(width: w * 0.12, height: h * 0.45).position(x: w / 2, y: h * 0.75)
                Ellipse().fill(color).frame(width: w, height: h * 0.62).position(x: w / 2, y: h * 0.36)
            }
        }
    }
}

#Preview {
    ScrollView {
        ForEach(GoalCategory.allCases) { category in
            SceneBackdrop(category: category)
                .frame(height: 180)
                .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
                .padding(.horizontal)
        }
    }
}
