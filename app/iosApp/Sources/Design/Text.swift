import SwiftUI

private let displayTracking: CGFloat = -0.04
private let titleTracking: CGFloat = -0.03
private let eyebrowTracking: CGFloat = 0.1

enum TextStyles {
    static let display = Font.system(size: Tokens.FontSize.display, weight: .black)
    static let title = Font.system(size: Tokens.FontSize.title, weight: .black)
    static let body = Font.system(size: Tokens.FontSize.body)
    static let bodyStrong = Font.system(size: Tokens.FontSize.body, weight: .bold)
    static let small = Font.system(size: Tokens.FontSize.small)
    static let amount = Font.system(size: Tokens.FontSize.small, design: .monospaced)
    static let eyebrow = Font.system(size: Tokens.FontSize.eyebrow, design: .monospaced)
}

struct Eyebrow: View {
    let text: String
    var color: Color = Tokens.Colors.muted

    init(_ text: String, color: Color = Tokens.Colors.muted) {
        self.text = text
        self.color = color
    }

    var body: some View {
        Text(text.uppercased())
            .font(TextStyles.eyebrow)
            .tracking(Tokens.FontSize.eyebrow * eyebrowTracking)
            .foregroundStyle(color)
    }
}

struct DisplayText: View {
    let text: String
    var color: Color = Tokens.Colors.ink

    init(_ text: String, color: Color = Tokens.Colors.ink) {
        self.text = text
        self.color = color
    }

    var body: some View {
        Text(text)
            .font(TextStyles.display)
            .tracking(Tokens.FontSize.display * displayTracking)
            .foregroundStyle(color)
    }
}

struct TitleText: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text)
            .font(TextStyles.title)
            .tracking(Tokens.FontSize.title * titleTracking)
            .foregroundStyle(Tokens.Colors.ink)
    }
}
