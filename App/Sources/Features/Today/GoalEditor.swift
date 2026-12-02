import SwiftUI

/// Editable goal state, kept separate from the view so it can be validated and tested.
struct GoalForm {
    var title = ""
    var category: GoalCategory = .run
    var cadence: Cadence = .daily
    var timesPerWeek = 3
    var hasWindow = true
    var windowStart = Calendar.current.date(bySettingHour: 6, minute: 0, second: 0, of: .now) ?? .now
    var windowMinutes = 60
    var targetDate = Calendar.current.date(byAdding: .month, value: 3, to: .now) ?? .now

    static let windowLengths = [30, 60, 90, 120, 180]

    var isValid: Bool { !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }

    func draft(userID: UUID, circleID: UUID) -> GoalDraft {
        let parts = Calendar.current.dateComponents([.hour, .minute], from: windowStart)
        let start = (parts.hour ?? 0) * 60 + (parts.minute ?? 0)
        let usesWindow = hasWindow && cadence != .overall
        return GoalDraft(
            userID: userID,
            circleID: circleID,
            title: title.trimmingCharacters(in: .whitespacesAndNewlines),
            category: category,
            cadence: cadence,
            timesPerWeek: cadence == .weekly ? timesPerWeek : nil,
            windowStart: usesWindow ? min(start, 1439) : nil,
            windowEnd: usesWindow ? min(start + windowMinutes, 1440) : nil,
            timezone: TimeZone.current.identifier,
            targetDate: cadence == .overall ? targetDate.formatted(.iso8601.year().month().day()) : nil
        )
    }
}

struct GoalEditor: View {
    @Binding var form: GoalForm

    private let columns = [GridItem(.adaptive(minimum: 96), spacing: 10)]

    var body: some View {
        VStack(alignment: .leading, spacing: 26) {
            section("What are you chasing?") {
                SoftField(placeholder: "Run 5k before work", text: $form.title)
            }

            section("What kind of thing is it?") {
                LazyVGrid(columns: columns, spacing: 10) {
                    ForEach(GoalCategory.allCases) { category in
                        let selected = form.category == category
                        Button {
                            Haptics.tap()
                            form.category = category
                        } label: {
                            VStack(spacing: 6) {
                                Image(systemName: category.symbol).font(.system(size: 20))
                                Text(category.label).font(Typeface.micro).lineLimit(1).minimumScaleFactor(0.8)
                            }
                            .frame(maxWidth: .infinity, minHeight: 70)
                            .foregroundStyle(selected ? Palette.paper : Palette.ink)
                            .background(selected ? Palette.moss : Palette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(selected ? .clear : Palette.line))
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(selected ? .isSelected : [])
                    }
                }
            }

            section("How often?") {
                Picker("Cadence", selection: $form.cadence) {
                    ForEach(Cadence.allCases) { Text($0.label).tag($0) }
                }
                .pickerStyle(.segmented)

                if form.cadence == .weekly {
                    Stepper("\(form.timesPerWeek) times a week", value: $form.timesPerWeek, in: 1...7)
                        .padding(.top, 6)
                }
                if form.cadence == .overall {
                    DatePicker("By", selection: $form.targetDate, in: Date.now..., displayedComponents: .date)
                        .padding(.top, 6)
                }
            }

            if form.cadence != .overall {
                section("When will you show proof?") {
                    Toggle("Set a check-in window", isOn: $form.hasWindow.animation())
                    if form.hasWindow {
                        DatePicker("Opens at", selection: $form.windowStart, displayedComponents: .hourAndMinute)
                        Picker("Stays open for", selection: $form.windowMinutes) {
                            ForEach(GoalForm.windowLengths, id: \.self) { minutes in
                                Text(minutes < 60 ? "\(minutes) min" : "\(minutes / 60)h\(minutes % 60 == 0 ? "" : " 30m")").tag(minutes)
                            }
                        }
                        Text("Proof can only be captured inside this window. That's what makes it count.")
                            .font(Typeface.caption)
                            .foregroundStyle(Palette.inkSoft)
                    }
                }
            }
        }
        .foregroundStyle(Palette.ink)
    }

    private func section<Content: View>(_ title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title).font(Typeface.display(20))
            content()
        }
    }
}

/// Sheet used from Today to add another goal.
struct NewGoalSheet: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    let circle: FriendCircle
    let onCreated: (Goal) -> Void

    @State private var form = GoalForm()
    @State private var errorMessage: String?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 20) {
                    GoalEditor(form: $form)
                    ErrorNote(message: errorMessage)
                }
                .padding(24)
            }
            .paperBackground()
            .safeAreaInset(edge: .bottom) {
                AsyncButton { await save() } label: { Text("Make the promise") }
                    .buttonStyle(PrimaryButtonStyle())
                    .disabled(!form.isValid)
                    .padding(.horizontal, 24)
                    .padding(.bottom, 8)
                    .background(Palette.paper)
            }
            .navigationTitle("New goal")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            }
        }
    }

    private func save() async {
        guard let userID = model.userID else { return }
        do {
            let goal = try await model.backend.createGoal(form.draft(userID: userID, circleID: circle.id))
            Haptics.press()
            onCreated(goal)
            dismiss()
        } catch {
            errorMessage = AppError.from(error).localizedDescription
        }
    }
}
