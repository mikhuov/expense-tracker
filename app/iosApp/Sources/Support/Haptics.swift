import Shared
import SwiftUI
import UIKit

extension View {
    func playsHaptics(_ haptics: Haptics) -> some View {
        task {
            for await haptic in haptics.requests {
                switch haptic {
                case .success:
                    UINotificationFeedbackGenerator().notificationOccurred(.success)
                case .impact:
                    UIImpactFeedbackGenerator(style: .heavy).impactOccurred()
                }
            }
        }
    }
}
