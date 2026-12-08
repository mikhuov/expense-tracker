import Shared
import SwiftUI

private let tailTipFraction: CGFloat = 0.7
private let bubbleStartScale: CGFloat = 0.85

private func mascotPath(_ segments: [PathSegment]) -> Path {
    func point(_ x: Float, _ y: Float) -> CGPoint {
        CGPoint(x: CGFloat(x), y: CGFloat(y))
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

private let markerSpace = CGAffineTransform(
    a: 1, b: 0, c: 0, d: CGFloat(MascotArt.shared.MARKER_SCALE_Y),
    tx: 0, ty: CGFloat(MascotArt.shared.MARKER_OFFSET_Y)
)
private let markerLine = mascotPath(MascotArt.shared.marker)
// Stroked first and squashed after, so the line's width is squashed with it, as in the drawing.
private let markerBody = markerLine
    .strokedPath(StrokeStyle(lineWidth: CGFloat(MascotArt.shared.MARKER_WIDTH), lineCap: .butt, lineJoin: .bevel))
    .applying(markerSpace)
private let markerStreaks = mascotPath(MascotArt.shared.streaks)
    .strokedPath(StrokeStyle(lineWidth: CGFloat(MascotArt.shared.STREAK_WIDTH)))
    .applying(markerSpace)
private let fogShapes = mascotPath(MascotArt.shared.fog)
private let fogTrail = markerLine
    .strokedPath(StrokeStyle(lineWidth: CGFloat(MascotArt.shared.FOG_TRAIL_WIDTH), lineCap: .round, lineJoin: .round))
    .applying(markerSpace)

// Drawn in screen points, so the blur radius is not scaled a second time by the drawing's transform.
private func drawFog(in context: GraphicsContext, toView: CGAffineTransform, scale: CGFloat) {
    context.drawLayer { fog in
        fog.addFilter(.blur(radius: CGFloat(MascotArt.shared.FOG_BLUR) * scale))
        fog.opacity = Double(MascotArt.shared.FOG_OPACITY)
        fog.fill(fogShapes.applying(toView), with: .color(Tokens.Colors.mascotFog))
    }
    context.drawLayer { trail in
        trail.addFilter(.blur(radius: CGFloat(MascotArt.shared.FOG_TRAIL_BLUR) * scale))
        trail.opacity = Double(MascotArt.shared.FOG_TRAIL_OPACITY)
        trail.fill(fogTrail.applying(toView), with: .color(Tokens.Colors.mascotFogTrail))
    }
}

// The marker gets its own layer so the pupils can be cut out of it, leaving the fog behind them.
private func drawMarker(in context: GraphicsContext, pupils: Path) {
    context.drawLayer { marker in
        marker.fill(markerBody, with: .color(Tokens.Colors.ink))
        marker.fill(markerStreaks, with: .color(Tokens.Colors.paper.opacity(Double(MascotArt.shared.STREAK_OPACITY))))
        marker.blendMode = .clear
        marker.fill(pupils, with: .color(Tokens.Colors.ink))
    }
}

private func drawInsideMouth(of art: MascotFrame, mouth: Path, in context: GraphicsContext) {
    context.fill(mouth, with: .color(Tokens.Colors.mascotLining))
    var inside = context
    inside.clip(to: mouth)
    let uvula = mascotPath(art.uvula)
    inside.fill(mascotPath(art.throat), with: .color(Tokens.Colors.mascotThroat))
    inside.fill(uvula, with: .color(Tokens.Colors.mascotUvula))
    inside.stroke(uvula, with: .color(Tokens.Colors.mascotUvulaEdge), lineWidth: CGFloat(MascotArt.shared.UVULA_EDGE_WIDTH))
    inside.fill(mascotPath(art.toothWhites), with: .color(Tokens.Colors.paper))
}

// The eye and cheek lines get a thin white halo all round and the mouth rim only outside the mouth,
// so the lines stay readable on the black marker.
private func drawInk(of art: MascotFrame, mouth: Path, in context: GraphicsContext) {
    let paper = GraphicsContext.Shading.color(Tokens.Colors.paper)
    let ink = GraphicsContext.Shading.color(Tokens.Colors.ink)
    let evenOdd = FillStyle(eoFill: true)
    let halo = CGFloat(MascotArt.shared.HALO_WIDTH)
    let eyeInk = mascotPath(art.eyeInk)
    let mouthInk = mascotPath(art.mouthInk)
    let cheekInk = mascotPath(art.cheekInk)
    context.stroke(eyeInk, with: paper, lineWidth: halo)
    context.fill(eyeInk, with: ink, style: evenOdd)
    var outside = context
    outside.clip(to: mouth, options: .inverse)
    outside.fill(mouthInk, with: paper, style: evenOdd)
    outside.stroke(mouthInk, with: paper, lineWidth: halo)
    context.fill(mouthInk, with: ink, style: evenOdd)
    context.fill(mascotPath(art.pupilInk), with: ink, style: evenOdd)
    context.fill(mascotPath(art.teethInk), with: ink, style: evenOdd)
    context.stroke(cheekInk, with: paper, lineWidth: CGFloat(MascotArt.shared.CHEEK_HALO_WIDTH))
    context.fill(cheekInk, with: ink, style: evenOdd)
}

struct Mascot: View {
    let art: MascotFrame

    var body: some View {
        let width = Tokens.Size.mascot * CGFloat(MascotArt.shared.VIEW_WIDTH / MascotArt.shared.BODY_WIDTH)
        let height = width * CGFloat(MascotArt.shared.VIEW_HEIGHT / MascotArt.shared.VIEW_WIDTH)
        Canvas { context, size in
            let scale = size.width / CGFloat(MascotArt.shared.VIEW_WIDTH)
            let toView = CGAffineTransform(scaleX: scale, y: scale)
                .translatedBy(x: -CGFloat(MascotArt.shared.VIEW_LEFT), y: -CGFloat(MascotArt.shared.VIEW_TOP))
            var drawing = context
            drawing.concatenate(toView)
            let mouth = mascotPath(art.mouth)

            drawFog(in: context, toView: toView, scale: scale)
            drawMarker(in: drawing, pupils: mascotPath(art.pupils))
            drawing.fill(mascotPath(art.eyeWhites), with: .color(Tokens.Colors.paper), style: FillStyle(eoFill: true))
            drawInsideMouth(of: art, mouth: mouth, in: drawing)
            drawInk(of: art, mouth: mouth, in: drawing)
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
        let faceHeight = Tokens.Size.mascot * CGFloat(MascotArt.shared.VIEW_HEIGHT / MascotArt.shared.BODY_WIDTH)
        Spacer().frame(height: faceHeight)
    }
}
