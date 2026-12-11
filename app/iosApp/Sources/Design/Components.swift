import Shared
import SwiftUI
import UIKit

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

// The system sheet floats inset from the screen edges on iOS 26, so sheets are drawn here like on Android.
extension View {
    func sheetHost<Item: Hashable, Content: View>(
        _ item: Item?,
        onDismiss: @escaping () -> Void,
        @ViewBuilder content: @escaping (Item) -> Content
    ) -> some View {
        overlay {
            GeometryReader { proxy in
                ZStack(alignment: .bottom) {
                    if item != nil {
                        Tokens.Colors.ink.opacity(scrimOpacity)
                            .ignoresSafeArea()
                            .onTapGesture(perform: onDismiss)
                            .transition(.opacity)
                    }
                    if let item {
                        SheetPanel(height: (proxy.size.height + proxy.safeAreaInsets.top + proxy.safeAreaInsets.bottom) * sheetHeightFraction) {
                            content(item)
                        }
                        .accessibilityAddTraits(.isModal)
                        .accessibilityAction(.escape, onDismiss)
                        .transition(.move(edge: .bottom))
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
                .ignoresSafeArea(.container, edges: .bottom)
            }
            .animation(.easeOut(duration: Tokens.Motion.slideMs / 1000), value: item)
        }
    }
}

private struct SheetPanel<Content: View>: View {
    let height: CGFloat
    @ViewBuilder let content: () -> Content

    var body: some View {
        let shape = UnevenRoundedRectangle(topLeadingRadius: Tokens.Radius.card, topTrailingRadius: Tokens.Radius.card)
        content()
            .frame(maxWidth: .infinity, alignment: .top)
            .frame(height: height, alignment: .top)
            .background(Tokens.Colors.paper)
            .clipShape(shape)
            .overlay {
                shape
                    .strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.regular)
                    .padding(.bottom, -Tokens.Border.regular)
                    .allowsHitTesting(false)
            }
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
    var isRaised: Bool = true
    @ViewBuilder let content: () -> Content

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: Tokens.Radius.card)
        VStack(alignment: .leading, spacing: 0, content: content)
            .padding(Tokens.Space.l)
            .frame(maxWidth: .infinity, alignment: .leading)
            .surface(shape, fill: background)
            .hardShadow(shape, offset: isRaised ? Tokens.Shadow.regular : 0)
    }
}

struct RowGroup<Content: View>: View {
    @ViewBuilder let content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 0, content: content)
            .padding(.horizontal, Tokens.Space.l)
            .padding(.vertical, Tokens.Space.xxs)
            .frame(maxWidth: .infinity, alignment: .leading)
            .surface(RoundedRectangle(cornerRadius: Tokens.Radius.card), fill: Tokens.Colors.paper)
    }
}

enum PillVariant {
    case outline, solid, accent
}

struct PressableButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? Tokens.Motion.pressScale : 1)
            .animation(.easeOut(duration: Tokens.Motion.pressMs / 1000), value: configuration.isPressed)
    }
}

// A quick tap inside a scroll view never reports the button as pressed, so the haptic goes with the tap instead.
private func withTapHaptic(_ action: @escaping () -> Void) -> () -> Void {
    {
        UIImpactFeedbackGenerator(style: .medium).impactOccurred()
        action()
    }
}

struct PillButton: View {
    let label: String
    var variant: PillVariant = .outline
    var enabled: Bool = true
    var fullWidth: Bool = false
    let action: () -> Void

    var body: some View {
        Pill(label: label, variant: variant, enabled: enabled, fullWidth: fullWidth, hasHaptic: enabled && variant == .accent, action: action)
    }
}

private struct Pill: View {
    let label: String
    let variant: PillVariant
    let enabled: Bool
    let fullWidth: Bool
    let hasHaptic: Bool
    let action: () -> Void

    var body: some View {
        Button(action: hasHaptic ? withTapHaptic(action) : action) {
            Text(label)
                .textStyle(TextStyles.bodyStrong, color: contentColor)
                .frame(maxWidth: fullWidth ? .infinity : nil, minHeight: Tokens.Size.control)
                .padding(.horizontal, Tokens.Space.l)
                .surface(Capsule(), fill: fillColor, border: enabled ? Tokens.Colors.ink : Tokens.Colors.line)
                .hardShadow(Capsule(), offset: isRaised ? Tokens.Shadow.small : 0)
        }
        .buttonStyle(PressableButtonStyle())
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
        Pill(label: label, variant: .outline, enabled: true, fullWidth: false, hasHaptic: true, action: action)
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
private let nextMark = "›"
private let closedMark = "▸"
private let detailSeparator = "·"
private let chosenMark = "✓"
private let daysInWeek = 7
private let monthsInRow = 4
private let calendarAmountMinScale = 0.6
private let chevronTip = 0.25
private let chevronTail = 0.75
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
    var focusOnOpen: Bool = false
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
        .onAppear {
            text = value
            if focusOnOpen { isFocused = true }
        }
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
    let label: String?
    let chips: [TypeChip]
    var error: String?
    var addLabel: String?
    var onAdd: (() -> Void)?
    var isChoice: Bool = true
    let onSelect: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Tokens.Space.xs) {
            if let label {
                Eyebrow(label)
            }
            FlowLayout(spacing: Tokens.Space.xs) {
                ForEach(chips, id: \.id) { chip in
                    ChipButton(name: chip.name, colour: chip.colour, isSelected: chip.isSelected, isChoice: isChoice, action: { onSelect(chip.id) })
                }
                if let addLabel, let onAdd {
                    ChipButton(name: addLabel, colour: nil, isSelected: false, isChoice: false, action: onAdd)
                }
            }
            if let error {
                FieldErrorText(error)
            }
        }
    }
}

struct FilterChips: View {
    let chips: [FilterChip]
    let onSelect: (String?) -> Void

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: Tokens.Space.xs) {
                ForEach(chips, id: \.self) { chip in
                    ChipButton(name: chip.name, colour: chip.colour, isSelected: chip.isSelected, action: { onSelect(chip.typeId) })
                }
            }
        }
    }
}

private struct ChipButton: View {
    let name: String
    let colour: TypeColour?
    let isSelected: Bool
    var isChoice: Bool = true
    let action: () -> Void

    var body: some View {
        let background = isSelected ? Tokens.Colors.ink : Tokens.Colors.paper
        let content = isSelected ? Tokens.Colors.paper : Tokens.Colors.ink
        Button(action: action) {
            HStack(spacing: Tokens.Space.xs) {
                if let colour {
                    TypeDot(colour: colour, edge: content)
                }
                Text(name).textStyle(TextStyles.label, color: content)
            }
            .padding(.horizontal, Tokens.Space.m)
            .padding(.vertical, Tokens.Space.xs)
            .background(Capsule().fill(background))
            .overlay(Capsule().strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.thin))
        }
        .buttonStyle(PressableButtonStyle())
        .accessibilityAddTraits(isChoice && isSelected ? .isSelected : [])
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
            .buttonStyle(PressableButtonStyle())
            if let error {
                FieldErrorText(error)
            }
        }
    }
}

struct CodeBlock: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text)
            .textStyle(TextStyles.amount)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(Tokens.Space.m)
            .surface(
                RoundedRectangle(cornerRadius: Tokens.Radius.inner),
                fill: Tokens.Colors.paper,
                border: Tokens.Colors.ink
            )
    }
}

struct ProblemRow: View {
    let title: String
    let message: String

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(title).textStyle(TextStyles.bodyStrong)
            Text(message).textStyle(TextStyles.fieldError)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, Tokens.Space.m)
        .modifier(BottomLine(isShown: true))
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
    var tag: String?
    var onClick: (() -> Void)?

    var body: some View {
        Tappable(onClick: onClick) {
            HStack(alignment: .center, spacing: Tokens.Space.xs) {
                RowLabel(text: label, style: TextStyles.body)
                if let detail {
                    Text(detail).textStyle(TextStyles.small, color: Tokens.Colors.muted).fixedSize()
                }
                if let tag {
                    TagPill(text: tag, hasLeadingSpace: false)
                }
                DottedLeader()
                Text(amount).textStyle(TextStyles.amount, color: Tokens.Colors.ink).fixedSize()
            }
            .padding(.vertical, Tokens.Space.xs)
        }
    }
}

private struct RowLabel: View {
    let text: String
    let style: TextStyle
    var color: Color?

    var body: some View {
        Text(text).textStyle(style, color: color).lineLimit(1)
    }
}

private struct DottedLeader: View {
    var body: some View {
        let dot = Tokens.Border.regular
        HorizontalLine()
            .stroke(Tokens.Colors.leader, style: StrokeStyle(lineWidth: dot, dash: [dot, dot * 2]))
            .frame(minWidth: Tokens.Space.l, maxHeight: dot)
            .layoutPriority(-1)
    }
}

private struct TypeDot: View {
    let colour: TypeColour
    var edge: Color = Tokens.Colors.ink

    var body: some View {
        Circle()
            .fill(colour.color)
            .overlay(Circle().strokeBorder(edge, lineWidth: Tokens.Border.thin))
            .frame(width: Tokens.Size.dot, height: Tokens.Size.dot)
    }
}

private struct Tappable<Content: View>: View {
    let onClick: (() -> Void)?
    @ViewBuilder let content: () -> Content

    var body: some View {
        if let onClick {
            Button(action: onClick) { content().contentShape(Rectangle()) }
                .buttonStyle(PressableButtonStyle())
        } else {
            content()
        }
    }
}

struct ExpandableLedgerRow: View {
    let label: String
    let amount: String
    let isOpen: Bool
    let onToggle: () -> Void

    var body: some View {
        Tappable(onClick: onToggle) {
            HStack(spacing: Tokens.Space.xs) {
                HStack(spacing: Tokens.Space.xxs) {
                    RowLabel(text: label, style: TextStyles.body)
                    Text(isOpen ? openMark : closedMark).textStyle(TextStyles.tag).fixedSize()
                }
                DottedLeader()
                Text(amount).textStyle(TextStyles.amount).fixedSize()
            }
            .padding(.vertical, Tokens.Space.xs)
        }
    }
}

struct BreakdownRow: View {
    let label: String
    let amount: String
    var detail: String?
    var isDue: Bool = false
    var onClick: (() -> Void)?

    var body: some View {
        let color = isDue ? Tokens.Colors.muted : Tokens.Colors.ink
        Tappable(onClick: onClick) {
            HStack(spacing: Tokens.Space.xs) {
                HStack(spacing: Tokens.Space.xxs) {
                    RowLabel(text: label, style: TextStyles.small, color: color)
                    if let detail {
                        Text("\(detailSeparator) \(detail)").textStyle(TextStyles.small).fixedSize()
                    }
                }
                DottedLeader()
                Text(amount).textStyle(TextStyles.amount, color: color).fixedSize()
            }
            .padding(.leading, Tokens.Space.m)
            .padding(.vertical, Tokens.Space.xxs)
        }
    }
}

struct TotalRow: View {
    let label: String
    let amount: String
    var isNegative: Bool = false
    var hasRule: Bool = true

    var body: some View {
        let color = isNegative ? Tokens.Colors.danger : Tokens.Colors.ink
        VStack(spacing: 0) {
            if hasRule {
                Rectangle()
                    .fill(Tokens.Colors.ink)
                    .frame(height: Tokens.Border.regular)
                    .padding(.top, Tokens.Space.xs)
                    .padding(.bottom, Tokens.Space.s)
            }
            HStack(spacing: 0) {
                Text(label).textStyle(TextStyles.totalLabel, color: color)
                Spacer()
                Text(amount).textStyle(TextStyles.amountTotal, color: color)
            }
        }
    }
}

struct DotLedgerRow: View {
    let label: String
    let amount: String
    let colour: TypeColour
    var detail: String?
    var tag: String?
    var onClick: (() -> Void)?

    var body: some View {
        Tappable(onClick: onClick) {
            HStack(spacing: 0) {
                TypeDot(colour: colour)
                RowLabel(text: label, style: TextStyles.body)
                    .padding(.leading, Tokens.Space.xs)
                if let detail {
                    Text("\(detailSeparator) \(detail)")
                        .textStyle(TextStyles.small)
                        .fixedSize()
                        .padding(.leading, Tokens.Space.xs)
                }
                if let tag {
                    TagPill(text: tag)
                }
                DottedLeader().padding(.horizontal, Tokens.Space.xs).layoutPriority(-1)
                Text(amount).textStyle(TextStyles.amount).fixedSize()
            }
            .padding(.vertical, Tokens.Space.xs)
        }
    }
}

private struct TagPill: View {
    let text: String
    var hasLeadingSpace = true

    var body: some View {
        Text(text.uppercased())
            .textStyle(TextStyles.tag)
            .fixedSize()
            .padding(.horizontal, Tokens.Space.xxs)
            .padding(.vertical, Tokens.Border.thin)
            .overlay(Capsule().strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.thin))
            .padding(.leading, hasLeadingSpace ? Tokens.Space.xs : 0)
    }
}

struct OfflineBanner: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text)
            .textStyle(TextStyles.small, color: Tokens.Colors.ink)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, Tokens.Space.l)
            .padding(.vertical, Tokens.Space.xs)
            .background(Tokens.Colors.violetLight, ignoresSafeAreaEdges: [])
            .overlay(alignment: .bottom) {
                Rectangle().fill(Tokens.Colors.ink).frame(height: Tokens.Border.thin)
            }
    }
}

private struct BottomLine: ViewModifier {
    let isShown: Bool

    func body(content: Content) -> some View {
        content.overlay(alignment: .bottom) {
            if isShown {
                Rectangle().fill(Tokens.Colors.line).frame(height: Tokens.Border.thin)
            }
        }
    }
}

struct ListRow: View {
    let label: String
    var value: String?
    var isSelected: Bool = false
    var hasRule: Bool = true
    var onClick: (() -> Void)?

    var body: some View {
        let mark: String? = isSelected ? chosenMark : (onClick != nil ? nextMark : nil)
        let trailing = [value, mark].compactMap { $0 }.joined(separator: " ")
        Tappable(onClick: onClick) {
            HStack(spacing: 0) {
                RowLabel(text: label, style: TextStyles.body)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if !trailing.isEmpty {
                    Text(trailing).textStyle(TextStyles.small).fixedSize().padding(.leading, Tokens.Space.s)
                }
            }
            .padding(.vertical, Tokens.Space.m)
            .modifier(BottomLine(isShown: hasRule))
        }
    }
}

struct TypeRow: View {
    let name: String
    let detail: String
    let colour: TypeColour
    var onClick: (() -> Void)?

    var body: some View {
        Tappable(onClick: onClick) {
            HStack(spacing: 0) {
                Circle()
                    .fill(colour.color)
                    .overlay(Circle().strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.regular))
                    .frame(width: Tokens.Size.swatch, height: Tokens.Size.swatch)
                    .padding(.trailing, Tokens.Space.m)
                VStack(alignment: .leading, spacing: 0) {
                    Text(name).textStyle(TextStyles.bodyStrong).lineLimit(1)
                    Text(detail).textStyle(TextStyles.small, color: Tokens.Colors.muted)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if onClick != nil {
                    Text(nextMark).textStyle(TextStyles.small).padding(.leading, Tokens.Space.s)
                }
            }
            .padding(.vertical, Tokens.Space.m)
            .modifier(BottomLine(isShown: true))
        }
    }
}

struct ToggleRow: View {
    let label: String
    let isOn: Bool
    let onLabel: String
    let offLabel: String
    let onToggle: () -> Void

    var body: some View {
        HStack(spacing: 0) {
            Text(label).textStyle(TextStyles.body).frame(maxWidth: .infinity, alignment: .leading)
            ChipButton(name: isOn ? onLabel : offLabel, colour: nil, isSelected: isOn, action: onToggle)
        }
        .padding(.vertical, Tokens.Space.s)
        .modifier(BottomLine(isShown: true))
    }
}

struct StepRow: View {
    let number: String
    let label: String
    let isDone: Bool
    let onClick: () -> Void

    var body: some View {
        Tappable(onClick: isDone ? nil : onClick) {
            HStack(spacing: Tokens.Space.s) {
                Text(isDone ? chosenMark : number)
                    .textStyle(TextStyles.label, color: isDone ? Tokens.Colors.paper : Tokens.Colors.ink)
                    .frame(width: Tokens.Size.stepMark, height: Tokens.Size.stepMark)
                    .background(Circle().fill(isDone ? Tokens.Colors.ink : Tokens.Colors.paper))
                    .overlay(Circle().strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.thin))
                Text(label)
                    .textStyle(TextStyles.body, color: isDone ? Tokens.Colors.muted : Tokens.Colors.ink)
                    .strikethrough(isDone, color: Tokens.Colors.muted)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if !isDone {
                    Text(nextMark).textStyle(TextStyles.small)
                }
            }
            .padding(.vertical, Tokens.Space.m)
            .modifier(BottomLine(isShown: true))
        }
    }
}

struct ColourSwatches: View {
    let label: String
    let swatches: [ColourSwatch]
    var error: String?
    let onSelect: (TypeColour) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Tokens.Space.xs) {
            VStack(alignment: .leading, spacing: Tokens.Space.s) {
                Eyebrow(label)
                FlowLayout(spacing: Tokens.Space.s) {
                    ForEach(swatches, id: \.colour) { swatch in
                        SwatchButton(colour: swatch.colour, isSelected: swatch.isSelected, action: { onSelect(swatch.colour) })
                    }
                }
            }
            if let error {
                FieldErrorText(error)
            }
        }
    }
}

private struct SwatchButton: View {
    let colour: TypeColour
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        let ringGap = Tokens.Border.thin + Tokens.Border.regular / 2
        Button(action: action) {
            Circle()
                .fill(colour.color)
                .overlay(Circle().strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.thin))
                .frame(width: Tokens.Size.swatch, height: Tokens.Size.swatch)
                .background(
                    Circle()
                        .stroke(isSelected ? Tokens.Colors.violet : Color.clear, lineWidth: Tokens.Border.regular)
                        .padding(-ringGap)
                )
                .padding(Tokens.Border.regular + Tokens.Border.thin)
        }
        .buttonStyle(PressableButtonStyle())
    }
}

struct DayGrid: View {
    let days: [DayOption]
    let onSelect: (Int) -> Void

    var body: some View {
        let weeks = stride(from: 0, to: days.count, by: daysInWeek).map { Array(days[$0..<min($0 + daysInWeek, days.count)]) }
        VStack(spacing: Tokens.Space.xs) {
            ForEach(Array(weeks.enumerated()), id: \.offset) { _, week in
                HStack(spacing: 0) {
                    ForEach(week, id: \.day) { day in
                        DayButton(label: day.label, isSelected: day.isSelected, action: { onSelect(Int(day.day)) })
                            .frame(maxWidth: .infinity)
                    }
                    ForEach(0..<(daysInWeek - week.count), id: \.self) { _ in
                        Color.clear.frame(maxWidth: .infinity, maxHeight: 0)
                    }
                }
            }
        }
    }
}

private struct DayButton: View {
    let label: String
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(label)
                .textStyle(TextStyles.label, color: isSelected ? Tokens.Colors.paper : Tokens.Colors.ink)
                .frame(width: Tokens.Size.iconButton, height: Tokens.Size.iconButton)
                .background(Circle().fill(isSelected ? Tokens.Colors.ink : Color.clear))
                .contentShape(Circle())
        }
        .buttonStyle(PressableButtonStyle())
    }
}

struct MonthGrid: View {
    let months: [MonthOption]
    let onSelect: (String) -> Void

    var body: some View {
        let rows = stride(from: 0, to: months.count, by: monthsInRow).map { Array(months[$0..<min($0 + monthsInRow, months.count)]) }
        VStack(spacing: Tokens.Space.s) {
            ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                HStack(spacing: 0) {
                    ForEach(row, id: \.month) { month in
                        ChipButton(name: month.label, colour: nil, isSelected: month.isSelected, action: { onSelect(month.month) })
                            .frame(maxWidth: .infinity)
                    }
                }
            }
        }
    }
}

struct SegmentedControl: View {
    let options: [String]
    let selectedIndex: Int
    let onSelect: (Int) -> Void

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(options.enumerated()), id: \.offset) { index, option in
                let isOn = index == selectedIndex
                Button(action: { onSelect(index) }) {
                    Text(option)
                        .textStyle(TextStyles.label, color: isOn ? Tokens.Colors.paper : Tokens.Colors.ink)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, Tokens.Space.xs)
                        .background(Capsule().fill(isOn ? Tokens.Colors.ink : Tokens.Colors.paper))
                        .contentShape(Capsule())
                }
                .buttonStyle(PressableButtonStyle())
            }
        }
        .padding(Tokens.Space.xxs)
        .overlay(Capsule().strokeBorder(Tokens.Colors.ink, lineWidth: Tokens.Border.thin))
    }
}

struct Fab: View {
    let label: String
    let action: () -> Void

    var body: some View {
        PillButton(label: label, variant: .accent, action: action)
            .padding(.trailing, Tokens.Space.l)
            .padding(.bottom, Tokens.Size.control + Tokens.Space.xl)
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
    var onClick: (() -> Void)?

    var body: some View {
        Tappable(onClick: onClick) { row }
    }

    private var row: some View {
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
                Button(action: withTapHaptic(item.action)) {
                    Text(item.label)
                        .textStyle(TextStyles.small, color: item.selected ? Tokens.Colors.paper : Tokens.Colors.ink)
                        .lineLimit(1)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, Tokens.Space.s)
                        .background(Capsule().fill(item.selected ? Tokens.Colors.ink : Tokens.Colors.paper))
                }
                .buttonStyle(PressableButtonStyle())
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
            VStack(alignment: .leading, spacing: Tokens.Space.m) {
                content()
                Spacer().frame(height: Tokens.Size.control + Tokens.Space.xxl)
            }
            .padding(Tokens.Space.l)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .background(Tokens.Colors.paper)
    }
}

private enum StepDirection {
    case previous, next
}

private struct Chevron: Shape {
    let direction: StepDirection

    func path(in rect: CGRect) -> Path {
        let tip = direction == .previous ? chevronTip : chevronTail
        let tail = direction == .previous ? chevronTail : chevronTip
        var path = Path()
        path.move(to: CGPoint(x: rect.width * tail, y: 0))
        path.addLine(to: CGPoint(x: rect.width * tip, y: rect.height / 2))
        path.addLine(to: CGPoint(x: rect.width * tail, y: rect.height))
        return path
    }
}

private struct StepButton: View {
    let direction: StepDirection
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: withTapHaptic(action)) {
            Chevron(direction: direction)
                .stroke(Tokens.Colors.ink, style: StrokeStyle(lineWidth: Tokens.Border.bold, lineCap: .round, lineJoin: .round))
                .frame(width: Tokens.Size.chevron, height: Tokens.Size.chevron)
                .frame(width: Tokens.Size.stepButton, height: Tokens.Size.stepButton)
                .surface(Circle(), fill: Tokens.Colors.paper)
                .hardShadow(Circle(), offset: Tokens.Shadow.small)
                .contentShape(Circle())
        }
        .buttonStyle(PressableButtonStyle())
        .accessibilityLabel(label)
    }
}

struct MonthHeader: View {
    let title: String
    var caption: String?
    let previousLabel: String
    let nextLabel: String
    let onPrevious: () -> Void
    let onNext: () -> Void

    var body: some View {
        HStack(spacing: 0) {
            StepButton(direction: .previous, label: previousLabel, action: onPrevious)
            Spacer()
            VStack(spacing: 0) {
                if let caption {
                    Eyebrow(caption)
                }
                TitleText(title)
            }
            Spacer()
            StepButton(direction: .next, label: nextLabel, action: onNext)
        }
    }
}

struct CalendarGrid: View {
    let weekdays: [String]
    let weeks: [[CalendarCell]]
    let onSelect: (String) -> Void

    var body: some View {
        VStack(spacing: Tokens.Space.xxs) {
            HStack(spacing: Tokens.Space.xxs) {
                ForEach(Array(weekdays.enumerated()), id: \.offset) { _, weekday in
                    Eyebrow(weekday).frame(maxWidth: .infinity)
                }
            }
            ForEach(Array(weeks.enumerated()), id: \.offset) { _, week in
                HStack(spacing: Tokens.Space.xxs) {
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
        ZStack {
            if let day {
                CalendarDayButton(day: day, action: { onSelect(day.date) })
            }
        }
        .frame(maxWidth: .infinity, minHeight: Tokens.Size.calendarCell, maxHeight: Tokens.Size.calendarCell)
    }
}

private struct CalendarDayButton: View {
    let day: CalendarDay
    let action: () -> Void

    var body: some View {
        if day.isOutside {
            cell
        } else {
            Button(action: action) { cell.contentShape(Rectangle()) }
                .buttonStyle(PressableButtonStyle())
        }
    }

    private var fill: Color {
        if day.isOutside { return Color.clear }
        return day.isSelected ? Tokens.Colors.ink : Tokens.Colors.stock
    }

    private var edge: Color {
        day.isToday && !day.isSelected ? Tokens.Colors.ink : Color.clear
    }

    private var labelColor: Color {
        if day.isOutside { return Tokens.Colors.line }
        return day.isSelected ? Tokens.Colors.paper : Tokens.Colors.ink
    }

    private var amountColor: Color {
        if day.isAmountDue { return Tokens.Colors.leader }
        return day.isSelected ? Tokens.Colors.paper : Tokens.Colors.ink
    }

    private var cell: some View {
        let shape = RoundedRectangle(cornerRadius: Tokens.Radius.inner)
        return VStack(spacing: 0) {
            Text(day.label).textStyle(TextStyles.bodyStrong, color: labelColor)
            Spacer(minLength: 0)
            if let amount = day.amount {
                Text(amount)
                    .textStyle(TextStyles.calendarAmount, color: amountColor)
                    .lineLimit(1)
                    .minimumScaleFactor(calendarAmountMinScale)
            }
        }
        .padding(.horizontal, Tokens.Border.regular)
        .padding(.vertical, Tokens.Space.xs)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(shape.fill(fill))
        .overlay(shape.strokeBorder(edge, lineWidth: Tokens.Border.regular))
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
                    content(item)
                        .accessibilityAddTraits(.isModal)
                        .accessibilityAction(.escape, onDismiss)
                        .padding(.horizontal, Tokens.Space.xl)
                }
                .transition(.opacity)
            }
        }
        .animation(.easeOut(duration: Tokens.Motion.durationMs / 1000), value: item)
    }
}
