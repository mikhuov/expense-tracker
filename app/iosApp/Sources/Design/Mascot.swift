import Shared
import SwiftUI

private let tailTipFraction: CGFloat = 0.7
private let bubbleStartScale: CGFloat = 0.85

private func mascotPath(_ segments: [PathSegment], scale: CGFloat) -> Path {
    let left = CGFloat(MascotArt.shared.VIEW_LEFT)
    let top = CGFloat(MascotArt.shared.VIEW_TOP)
    func point(_ x: Float, _ y: Float) -> CGPoint {
        CGPoint(x: (CGFloat(x) - left) * scale, y: (CGFloat(y) - top) * scale)
    }
    var path = Path()
    for segment in segments {
        switch segment.kind {
        case .move:
            path.move(to: point(segment.x, segment.y))
        case .line:
            path.addLine(to: point(segment.x, segment.y))
        case .cubic:
            path.addCurve(
                to: point(segment.x, segment.y),
                control1: point(segment.x1, segment.y1),
                control2: point(segment.x2, segment.y2)
            )
        case .close:
            path.closeSubpath()
        }
    }
    return path
}

struct Mascot: View {
    let art: MascotFrame

    var body: some View {
        let width = Tokens.Size.mascot
        let height = width * CGFloat(MascotArt.shared.VIEW_HEIGHT / MascotArt.shared.VIEW_WIDTH)
        Canvas { context, size in
            let scale = size.width / CGFloat(MascotArt.shared.VIEW_WIDTH)
            let paper = GraphicsContext.Shading.color(Tokens.Colors.paper)
            let ink = GraphicsContext.Shading.color(Tokens.Colors.ink)

            context.fill(mascotPath(art.eyeWhites, scale: scale), with: paper, style: FillStyle(eoFill: true))

            var mouthArea = context
            mouthArea.clip(to: mascotPath(art.mouth, scale: scale))
            mouthArea.fill(mascotPath(art.toothWhites, scale: scale), with: paper)

            for stroke in art.strokes {
                let style = StrokeStyle(lineWidth: CGFloat(stroke.width) * scale, lineCap: .round, lineJoin: .round)
                context.stroke(mascotPath(stroke.path, scale: scale), with: ink, style: style)
            }
        }
        .frame(width: width, height: height)
    }
}

private struct BubbleShape: InsettableShape {
    var inset: CGFloat = 0

    func inset(by amount: CGFloat) -> BubbleShape {
        BubbleShape(inset: inset + amount)
    }

    func path(in rect: CGRect) -> Path {
        let bounds = rect.insetBy(dx: inset, dy: inset)
        let tail = Tokens.Size.bubbleTail
        let radius = max(Tokens.Radius.card - inset, 0)
        let bodyRight = bounds.maxX - tail
        let tailTop = bounds.midY - tail / 2
        let body = Path(
            roundedRect: CGRect(x: bounds.minX, y: bounds.minY, width: bodyRight - bounds.minX, height: bounds.height),
            cornerRadius: radius
        )
        var pointer = Path()
        pointer.move(to: CGPoint(x: bodyRight - radius, y: tailTop))
        pointer.addLine(to: CGPoint(x: bodyRight, y: tailTop))
        pointer.addLine(to: CGPoint(x: bounds.maxX, y: tailTop + tail * tailTipFraction))
        pointer.addLine(to: CGPoint(x: bodyRight, y: tailTop + tail))
        pointer.addLine(to: CGPoint(x: bodyRight - radius, y: tailTop + tail))
        pointer.closeSubpath()
        return body.union(pointer)
    }
}

struct SpeechBubble: View {
    let text: String
    let shownCharacters: Int

    private var typed: AttributedString {
        var attributed = AttributedString(text)
        let shown = min(max(shownCharacters, 0), attributed.characters.count)
        let start = attributed.index(attributed.startIndex, offsetByCharacters: shown)
        attributed[start...].foregroundColor = .clear
        return attributed
    }

    var body: some View {
        Text(typed)
            .textStyle(TextStyles.body)
            .fixedSize(horizontal: false, vertical: true)
            .padding(Tokens.Space.m)
            .padding(.trailing, Tokens.Size.bubbleTail)
            .frame(maxWidth: Tokens.Size.bubble + Tokens.Size.bubbleTail, alignment: .leading)
            .surface(BubbleShape(), fill: Tokens.Colors.paper)
            .hardShadow(BubbleShape(), offset: Tokens.Shadow.small)
    }
}

struct MascotOverlay: View {
    let faceVisible: Bool
    let bubbleVisible: Bool
    let text: String
    let shownCharacters: Int
    let art: MascotFrame
    let onTap: () -> Void

    var body: some View {
        VStack(alignment: .trailing, spacing: 0) {
            if faceVisible {
                Button(action: onTap) {
                    HStack(alignment: .center, spacing: 0) {
                        if bubbleVisible {
                            SpeechBubble(text: text, shownCharacters: shownCharacters)
                                .transition(.scale(scale: bubbleStartScale, anchor: .trailing).combined(with: .opacity))
                        }
                        Mascot(art: art)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(PressableButtonStyle(haptic: false))
                .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.easeOut(duration: Tokens.Motion.slideMs / 1000), value: faceVisible)
        .animation(.easeOut(duration: Tokens.Motion.durationMs / 1000), value: bubbleVisible)
    }
}

struct MascotClearance: View {
    var body: some View {
        Spacer().frame(height: Tokens.Size.mascot)
    }
}
