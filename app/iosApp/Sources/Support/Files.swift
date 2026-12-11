import Shared
import SwiftUI
import UIKit
import UniformTypeIdentifiers

extension View {
    func filePicker(isOpen: Bool, onChosen: @escaping (String?) -> Void, onClosed: @escaping () -> Void) -> some View {
        fileImporter(
            isPresented: Binding(get: { isOpen }, set: { isShown in if !isShown { onClosed() } }),
            allowedContentTypes: [.commaSeparatedText, .plainText]
        ) { result in
            guard case .success(let url) = result else { return }
            let isScoped = url.startAccessingSecurityScopedResource()
            defer { if isScoped { url.stopAccessingSecurityScopedResource() } }
            onChosen(try? String(contentsOf: url, encoding: .utf8))
        }
    }

    func fileSharer(
        file: ExportFile?,
        onShown: @escaping () -> Void,
        onFailed: @escaping () -> Void,
        onLeft: @escaping () -> Void
    ) -> some View {
        task(id: file) {
            guard let file else { return }
            guard let url = saved(file) else {
                onFailed()
                return
            }
            onShown()
            present(UIActivityViewController(activityItems: [url], applicationActivities: nil))
        }
        .onDisappear(perform: onLeft)
    }
}

private func saved(_ file: ExportFile) -> URL? {
    let folder = FileManager.default.temporaryDirectory.appendingPathComponent("exports", isDirectory: true)
    try? FileManager.default.removeItem(at: folder)
    let url = folder.appendingPathComponent(file.name)
    do {
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try file.text.write(to: url, atomically: true, encoding: .utf8)
        return url
    } catch {
        return nil
    }
}

private func present(_ controller: UIViewController) {
    let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
    guard var top = scene?.keyWindow?.rootViewController else { return }
    while let presented = top.presentedViewController {
        top = presented
    }
    top.present(controller, animated: true)
}
