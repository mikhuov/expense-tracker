import SwiftUI

extension View {
    func textStyle(_ style: TextStyle, color: Color? = nil) -> some View {
        font(.custom(style.fontName, size: style.size))
            .tracking(style.tracking)
            .foregroundStyle(color ?? style.color)
    }
}

struct Eyebrow: View {
    let text: String
    let color: Color

    init(_ text: String, color: Color = TextStyles.eyebrow.color) {
        self.text = text
        self.color = color
    }

    var body: some View {
        Text(text.uppercased()).textStyle(TextStyles.eyebrow, color: color)
    }
}

struct DisplayText: View {
    let text: String
    let color: Color

    init(_ text: String, color: Color = TextStyles.display.color) {
        self.text = text
        self.color = color
    }

    var body: some View {
        Text(text).textStyle(TextStyles.display, color: color)
    }
}

struct TitleText: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text).textStyle(TextStyles.title)
    }
}

struct BodyText: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text).textStyle(TextStyles.body)
    }
}

struct NoteText: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text).textStyle(TextStyles.small)
    }
}
