import Shared
import SwiftUI

extension View {
    func hardShadow<S: InsettableShape>(_ shape: S, offset: CGFloat) -> some View {
        background(shape.fill(Tokens.Colors.ink).offset(x: offset, y: offset))
    }

    func surface<S: InsettableShape>(_ shape: S, fill: Color, border: Color = Tokens.Colors.ink) -> some View {
        background(shape.fill(fill))
            .overlay(shape.strokeBorder(border, lineWidth: Tokens.Border.regular))
    }
}

private let sheetHeightFraction = 0.85

extension View {
    func sheetSurface() -> some View {
        presentationDetents([.fraction(sheetHeightFraction)])
            .presentationCornerRadius(Tokens.Radius.card)
            .presentationBackground(Tokens.Colors.paper)
            .presentationDragIndicator(.hidden)
    }
}

extension TypeColour {
    var color: Color {
        switch self {
        case .orange: Tokens.Colors.orange
        case .violet: Tokens.Colors.violet
        case .green: Tokens.Colors.typeGreen
        case .blue: Tokens.Colors.typeBlue
        case .yellow: Tokens.Colors.typeYellow
        case .pink: Tokens.Colors.typePink
        case .neutral: Tokens.Colors.leader
        }
    }
}

struct AppCard<Content: View>: View {
    var background: Color = Tokens.Colors.paper
    @ViewBuilder let content: () -> Content

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: Tokens.Radius.card)
        VStack(alignment: .leading, spacing: 0, content: content)
            .padding(Tokens.Space.l)
            .frame(maxWidth: .infinity, alignment: .leading)
            .surface(shape, fill: background)
            .hardShadow(shape, offset: Tokens.Shadow.regular)
    }
}

enum PillVariant {
    case outline, solid, accent
}

struct PressableButtonStyle: ButtonStyle {
    let haptic: Bool

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? Tokens.Motion.pressScale : 1)
            .animation(.easeOut(duration: Tokens.Motion.pressMs / 1000), value: configuration.isPressed)
            .sensoryFeedback(.impact(weight: .medium), trigger: configuration.isPressed) { _, isPressed in
                haptic && isPressed
            }
    }
}

struct PillButton: View {
    let label: String
    var variant: PillVariant = .outline
    var enabled: Bool = true
    var fullWidth: Bool = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(label)
                .textStyle(TextStyles.bodyStrong, color: contentColor)
                .frame(maxWidth: fullWidth ? .infinity : nil, minHeight: Tokens.Size.control)
                .padding(.horizontal, Tokens.Space.l)
                .surface(Capsule(), fill: fillColor, border: enabled ? Tokens.Colors.ink : Tokens.Colors.line)
                .hardShadow(Capsule(), offset: isRaised ? Tokens.Shadow.small : 0)
        }
        .buttonStyle(PressableButtonStyle(haptic: isRaised))
        .disabled(!enabled)
    }

    private var isRaised: Bool {
        enabled && variant == .accent
    }

    private var fillColor: Color {
        if !enabled { return Tokens.Colors.disabled }
        switch variant {
        case .solid: return Tokens.Colors.ink
        case .accent: return Tokens.Colors.orange
        case .outline: return Tokens.Colors.paper
        }
    }

    private var contentColor: Color {
        if !enabled { return Tokens.Colors.leader }
        return variant == .solid ? Tokens.Colors.paper : Tokens.Colors.ink
    }
}

struct BackButton: View {
    let label: String
    let action: () -> Void

    var body: some View {
        PillButton(label: label, action: action)
    }
}

struct AppTextField: View {
    let label: String
    let value: String
    var isSecret: Bool = false
    var keyboardType: UIKeyboardType = .default
    var contentType: UITextContentType?
    var onSubmit: () -> Void = {}
    let onValueChange: (String) -> Void

    @State private var text = ""
    @FocusState private var isFocused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: Tokens.Space.xs) {
            Eyebrow(label)
            field
                .textStyle(TextStyles.body, color: Tokens.Colors.ink)
                .tint(Tokens.Colors.ink)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .keyboardType(keyboardType)
                .textContentType(contentType)
                .onSubmit(onSubmit)
                .focused($isFocused)
                .padding(Tokens.Space.m)
                .surface(RoundedRectangle(cornerRadius: Tokens.Radius.inner), fill: Tokens.Colors.paper)
        }
        .onAppear { text = value }
        .onChange(of: text) { _, newText in
            if newText != value { onValueChange(newText) }
        }
        .onChange(of: value) { _, newValue in
            if !isFocused && newValue != text { text = newValue }
        }
    }

    @ViewBuilder
    private var field: some View {
        if isSecret {
            SecureField("", text: $text)
        } else {
            TextField("", text: $text)
        }
    }
}

struct ErrorNote: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text)
            .textStyle(TextStyles.body, color: Tokens.Colors.danger)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(Tokens.Space.m)
            .surface(
                RoundedRectangle(cornerRadius: Tokens.Radius.inner),
                fill: Tokens.Colors.dangerLight,
                border: Tokens.Colors.danger
            )
    }
}

private struct HorizontalLine: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.minX, y: rect.midY))
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.midY))
        return path
    }
}

struct LedgerRow: View {
    let label: String
    let amount: String
    var detail: String?

    var body: some View {
        let dot = Tokens.Border.regular
        HStack(alignment: .center, spacing: Tokens.Space.xs) {
            Text(label).textStyle(TextStyles.body, color: Tokens.Colors.ink)
            if let detail {
                Text(detail).textStyle(TextStyles.small, color: Tokens.Colors.muted)
            }
            HorizontalLine()
                .stroke(Tokens.Colors.leader, style: StrokeStyle(lineWidth: dot, dash: [dot, dot * 2]))
                .frame(height: dot)
            Text(amount).textStyle(TextStyles.amount, color: Tokens.Colors.ink)
        }
        .padding(.vertical, Tokens.Space.xs)
    }
}

private struct BarTrack: View {
    let share: Float
    let trackColor: Color
    let fillColor: Color

    var body: some View {
        GeometryReader { geometry in
            let clamped = CGFloat(min(max(share, 0), 1))
            ZStack(alignment: .leading) {
                Capsule().fill(trackColor)
                Capsule().fill(fillColor).frame(width: geometry.size.width * clamped)
            }
        }
        .frame(height: Tokens.Size.bar)
        .clipShape(Capsule())
    }
}

struct ProgressBar: View {
    let share: Float

    var body: some View {
        BarTrack(share: share, trackColor: Tokens.Colors.paper, fillColor: Tokens.Colors.ink)
            .overlay(Capsule().strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.thin))
    }
}

struct TypeBarRow: View {
    let name: String
    let share: Float
    let amount: String
    let colour: TypeColour

    var body: some View {
        HStack(spacing: 0) {
            Text(name)
                .textStyle(TextStyles.body, color: Tokens.Colors.ink)
                .lineLimit(1)
                .frame(width: Tokens.Size.typeName, alignment: .leading)
            BarTrack(share: share, trackColor: Tokens.Colors.track, fillColor: colour.color)
            Text(amount)
                .textStyle(TextStyles.amount, color: Tokens.Colors.ink)
                .frame(width: Tokens.Size.typeAmount, alignment: .trailing)
        }
        .padding(.vertical, Tokens.Space.xs)
    }
}

struct DockItem: Identifiable {
    let id: String
    let label: String
    let selected: Bool
    let action: () -> Void
}

struct TabDock: View {
    let items: [DockItem]

    var body: some View {
        HStack(spacing: 0) {
            ForEach(items) { item in
                Button(action: item.action) {
                    Text(item.label)
                        .textStyle(TextStyles.small, color: item.selected ? Tokens.Colors.paper : Tokens.Colors.ink)
                        .lineLimit(1)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, Tokens.Space.s)
                        .background(Capsule().fill(item.selected ? Tokens.Colors.ink : Tokens.Colors.paper))
                }
                .buttonStyle(PressableButtonStyle(haptic: false))
            }
        }
        .padding(Tokens.Space.xxs)
        .surface(Capsule(), fill: Tokens.Colors.paper)
        .hardShadow(Capsule(), offset: Tokens.Shadow.small)
    }
}

struct ScreenColumn<Content: View>: View {
    @ViewBuilder let content: () -> Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Tokens.Space.m, content: content)
                .padding(Tokens.Space.l)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .background(Tokens.Colors.paper)
    }
}
