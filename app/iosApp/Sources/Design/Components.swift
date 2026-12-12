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
        frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .overlay {
                UnevenRoundedRectangle(topLeadingRadius: Tokens.Radius.card, topTrailingRadius: Tokens.Radius.card)
                    .strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.regular)
                    .padding(.bottom, -Tokens.Border.regular)
                    .ignoresSafeArea()
                    .allowsHitTesting(false)
            }
            .presentationDetents([.fraction(sheetHeightFraction)])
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
    var placeholder: String?
    var error: String?
    var isSecret: Bool = false
    var isFreeText: Bool = false
    var keyboardType: UIKeyboardType = .default
    var contentType: UITextContentType?
    var onSubmit: () -> Void = {}
    let onValueChange: (String) -> Void

    @State private var text = ""
    @FocusState private var isFocused: Bool

    var body: some View {
        let isBad = error != nil
        VStack(alignment: .leading, spacing: Tokens.Space.xs) {
            Eyebrow(label)
            ZStack(alignment: .leading) {
                if let placeholder, text.isEmpty {
                    Text(placeholder).textStyle(TextStyles.body, color: Tokens.Colors.leader)
                }
                field
                    .textStyle(TextStyles.body, color: Tokens.Colors.ink)
                    .tint(Tokens.Colors.ink)
                    .textInputAutocapitalization(isFreeText ? .sentences : .never)
                    .autocorrectionDisabled(!isFreeText)
                    .keyboardType(keyboardType)
                    .textContentType(contentType)
                    .onSubmit(onSubmit)
                    .focused($isFocused)
            }
            .padding(Tokens.Space.m)
            .surface(
                RoundedRectangle(cornerRadius: Tokens.Radius.inner),
                fill: isBad ? Tokens.Colors.dangerLight : Tokens.Colors.paper,
                border: isBad ? Tokens.Colors.danger : Tokens.Colors.ink
            )
            if let error {
                FieldErrorText(error)
            }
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

private let currencySign = "€"
private let openMark = "▾"
private let previousMark = "‹"
private let nextMark = "›"
private let scrimOpacity = 0.4

private struct FieldErrorText: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text).textStyle(TextStyles.fieldError)
    }
}

struct AmountField: View {
    let label: String
    let value: String
    let placeholder: String
    var error: String?
    let onValueChange: (String) -> Void

    @State private var text = ""
    @FocusState private var isFocused: Bool

    var body: some View {
        let color = error == nil ? Tokens.Colors.ink : Tokens.Colors.danger
        VStack(alignment: .leading, spacing: Tokens.Space.xs) {
            Eyebrow(label)
            HStack(alignment: .firstTextBaseline, spacing: Tokens.Space.xxs) {
                Text(currencySign).textStyle(TextStyles.amountCurrency, color: color)
                ZStack(alignment: .leading) {
                    if text.isEmpty {
                        Text(placeholder).textStyle(TextStyles.amountLarge, color: Tokens.Colors.leader)
                    }
                    TextField("", text: $text)
                        .textStyle(TextStyles.amountLarge, color: color)
                        .tint(Tokens.Colors.ink)
                        .keyboardType(.numbersAndPunctuation)
                        .autocorrectionDisabled()
                        .focused($isFocused)
                }
            }
            if let error {
                FieldErrorText(error)
            }
        }
        .onAppear { text = value }
        .onChange(of: text) { _, newText in
            if newText != value { onValueChange(newText) }
        }
        .onChange(of: value) { _, newValue in
            if !isFocused && newValue != text { text = newValue }
        }
    }
}

struct FlowLayout: Layout {
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let frames = arrange(subviews, width: proposal.width ?? .infinity)
        let width = frames.map(\.maxX).max() ?? 0
        let height = frames.map(\.maxY).max() ?? 0
        return CGSize(width: width, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let frames = arrange(subviews, width: bounds.width)
        for (subview, frame) in zip(subviews, frames) {
            subview.place(at: CGPoint(x: bounds.minX + frame.minX, y: bounds.minY + frame.minY), proposal: .unspecified)
        }
    }

    private func arrange(_ subviews: Subviews, width: CGFloat) -> [CGRect] {
        var frames: [CGRect] = []
        var origin = CGPoint.zero
        var rowHeight: CGFloat = 0
        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if origin.x > 0 && origin.x + size.width > width {
                origin = CGPoint(x: 0, y: origin.y + rowHeight + spacing)
                rowHeight = 0
            }
            frames.append(CGRect(origin: origin, size: size))
            origin.x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
        }
        return frames
    }
}

struct TypeChips: View {
    let label: String
    let chips: [TypeChip]
    var error: String?
    let onSelect: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Tokens.Space.xs) {
            Eyebrow(label)
            FlowLayout(spacing: Tokens.Space.xs) {
                ForEach(chips, id: \.id) { chip in
                    TypeChipButton(chip: chip, action: { onSelect(chip.id) })
                }
            }
            if let error {
                FieldErrorText(error)
            }
        }
    }
}

private struct TypeChipButton: View {
    let chip: TypeChip
    let action: () -> Void

    var body: some View {
        let background = chip.isSelected ? Tokens.Colors.ink : Tokens.Colors.paper
        let content = chip.isSelected ? Tokens.Colors.paper : Tokens.Colors.ink
        Button(action: action) {
            HStack(spacing: Tokens.Space.xs) {
                Circle()
                    .fill(chip.colour.color)
                    .overlay(Circle().strokeBorder(content, lineWidth: Tokens.Border.thin))
                    .frame(width: Tokens.Size.dot, height: Tokens.Size.dot)
                Text(chip.name).textStyle(TextStyles.label, color: content)
            }
            .padding(.horizontal, Tokens.Space.m)
            .padding(.vertical, Tokens.Space.xs)
            .background(Capsule().fill(background))
            .overlay(Capsule().strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.thin))
        }
        .buttonStyle(PressableButtonStyle(haptic: false))
    }
}

struct FieldButton: View {
    let label: String
    let value: String
    var error: String?
    let action: () -> Void

    var body: some View {
        let isBad = error != nil
        VStack(alignment: .leading, spacing: Tokens.Space.xs) {
            Eyebrow(label)
            Button(action: action) {
                HStack(spacing: Tokens.Space.xs) {
                    Text(value).textStyle(TextStyles.body, color: Tokens.Colors.ink)
                    Spacer()
                    Text(openMark).textStyle(TextStyles.amount, color: Tokens.Colors.muted)
                }
                .padding(.horizontal, Tokens.Space.m)
                .frame(maxWidth: .infinity, minHeight: Tokens.Size.control)
                .surface(
                    RoundedRectangle(cornerRadius: Tokens.Radius.inner),
                    fill: isBad ? Tokens.Colors.dangerLight : Tokens.Colors.paper,
                    border: isBad ? Tokens.Colors.danger : Tokens.Colors.ink
                )
            }
            .buttonStyle(PressableButtonStyle(haptic: false))
            if let error {
                FieldErrorText(error)
            }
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
    var onClick: (() -> Void)?

    var body: some View {
        if let onClick {
            Button(action: onClick) { row }
                .buttonStyle(PressableButtonStyle(haptic: false))
        } else {
            row
        }
    }

    private var row: some View {
        let dot = Tokens.Border.regular
        return HStack(alignment: .center, spacing: Tokens.Space.xs) {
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
        .contentShape(Rectangle())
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

private struct RoundIconButton: View {
    let mark: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(mark)
                .textStyle(TextStyles.bodyStrong)
                .frame(width: Tokens.Size.iconButton, height: Tokens.Size.iconButton)
                .overlay(Circle().strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.thin))
                .contentShape(Circle())
        }
        .buttonStyle(PressableButtonStyle(haptic: false))
    }
}

struct MonthHeader: View {
    let title: String
    let onPrevious: () -> Void
    let onNext: () -> Void

    var body: some View {
        HStack(spacing: 0) {
            RoundIconButton(mark: previousMark, action: onPrevious)
            Spacer()
            TitleText(title)
            Spacer()
            RoundIconButton(mark: nextMark, action: onNext)
        }
    }
}

struct CalendarGrid: View {
    let weekdays: [String]
    let weeks: [[CalendarCell]]
    let onSelect: (String) -> Void

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 0) {
                ForEach(Array(weekdays.enumerated()), id: \.offset) { _, weekday in
                    Eyebrow(weekday).frame(maxWidth: .infinity)
                }
            }
            .padding(.bottom, Tokens.Space.xxs)
            ForEach(Array(weeks.enumerated()), id: \.offset) { _, week in
                HStack(spacing: 0) {
                    ForEach(Array(week.enumerated()), id: \.offset) { _, cell in
                        CalendarSlot(day: cell.day, onSelect: onSelect)
                    }
                }
            }
        }
    }
}

private struct CalendarSlot: View {
    let day: CalendarDay?
    let onSelect: (String) -> Void

    var body: some View {
        ZStack(alignment: .top) {
            Rectangle().fill(Tokens.Colors.line).frame(height: Tokens.Border.thin)
            if let day {
                CalendarDayButton(day: day, action: { onSelect(day.date) })
            }
        }
        .frame(maxWidth: .infinity, minHeight: Tokens.Size.calendarCell, maxHeight: Tokens.Size.calendarCell, alignment: .top)
    }
}

private struct CalendarDayButton: View {
    let day: CalendarDay
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(day.label)
                .textStyle(TextStyles.label, color: day.isToday ? Tokens.Colors.paper : Tokens.Colors.ink)
                .frame(width: Tokens.Size.calendarMark, height: Tokens.Size.calendarMark)
                .background(Circle().fill(day.isToday ? Tokens.Colors.ink : Color.clear))
                .padding(Tokens.Border.regular + Tokens.Border.thin)
                .overlay(Circle().strokeBorder(day.isSelected ? Tokens.Colors.violet : Color.clear, lineWidth: Tokens.Border.regular))
                .padding(.top, Tokens.Space.xxs)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                .contentShape(Rectangle())
        }
        .buttonStyle(PressableButtonStyle(haptic: false))
    }
}

struct ConfirmDialog: View {
    let title: String
    let message: String
    let confirmLabel: String
    let cancelLabel: String
    let onConfirm: () -> Void
    let onCancel: () -> Void

    var body: some View {
        AppCard {
            TitleText(title)
            Spacer().frame(height: Tokens.Space.xs)
            BodyText(message)
            Spacer().frame(height: Tokens.Space.l)
            HStack(spacing: Tokens.Space.xs) {
                Spacer()
                PillButton(label: cancelLabel, action: onCancel)
                PillButton(label: confirmLabel, variant: .solid, action: onConfirm)
            }
        }
    }
}

struct UnavailableNotice: View {
    let text: String
    let backLabel: String
    let onBack: () -> Void

    var body: some View {
        AppCard {
            BodyText(text)
            Spacer().frame(height: Tokens.Space.m)
            PillButton(label: backLabel, action: onBack)
        }
    }
}

extension View {
    func dialogHost<Item: Hashable, Content: View>(
        _ item: Item?,
        onDismiss: @escaping () -> Void,
        @ViewBuilder content: @escaping (Item) -> Content
    ) -> some View {
        overlay {
            if let item {
                ZStack {
                    Tokens.Colors.ink.opacity(scrimOpacity)
                        .ignoresSafeArea()
                        .onTapGesture(perform: onDismiss)
                    content(item).padding(.horizontal, Tokens.Space.xl)
                }
                .transition(.opacity)
            }
        }
        .animation(.easeOut(duration: Tokens.Motion.durationMs / 1000), value: item)
    }
}
