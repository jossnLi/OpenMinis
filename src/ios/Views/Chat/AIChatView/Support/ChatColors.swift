//
//  ChatColors.swift
//  Minis - chat page (AIChatView)
//
//  ChatColors: the chat UI's color palette (system colors, light / dark).
//
//  Map of the AIChatView files: AIChatView/AIChatView.swift.
//

import AVFoundation
import AVKit
import Combine
import GameController
import PhotosUI
import QuickLook
import QuickLook
import SwiftUI
import UIKit
import UniformTypeIdentifiers
import WebKit

// MARK: - Color Palette (clean light theme)

enum ChatColors {
    static let background = Color(UIColor.systemBackground)
    static let secondaryBg = Color(UIColor.secondarySystemBackground)
    static let inputIconBg = Color(UIColor.secondarySystemBackground)
    static let inputIconBorder = Color(UIColor { $0.userInterfaceStyle == .dark ? UIColor(white: 0.35, alpha: 1) : UIColor(white: 0, alpha: 0) })
    static let inputBg = Color(UIColor { $0.userInterfaceStyle == .dark ? UIColor(white: 0.12, alpha: 1) : .white })
    static let inputBorder = Color(UIColor.separator)
    static let primaryText = Color(UIColor.label)
    static let secondaryText = Color(UIColor.secondaryLabel)
    static let tertiaryText = Color(UIColor.tertiaryLabel)
    static let userBubble = Color(UIColor.tertiarySystemFill)
    static let toolBg = Color(UIColor.tertiarySystemGroupedBackground)
    static let toolBorder = Color(UIColor.separator).opacity(0.5)
    static let accent = Color(UIColor.label)
    static let sendButton = Color(UIColor.label)
    static let sendButtonDisabled = Color(UIColor.quaternaryLabel)

    // MARK: - Warm paper (session list / home)

    /// The v2 home surfaces. The conversation itself stays on
    /// systemBackground so long-form reading keeps neutral contrast; only the
    /// list, its cards and its chrome move to warm paper.
    static let paper = Color(UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 11/255, green: 10/255, blue: 8/255, alpha: 1)     // #0B0A08
            : UIColor(red: 247/255, green: 245/255, blue: 240/255, alpha: 1) // #F7F5F0
    })
    /// Card / row fill sitting on `paper`.
    static let paperCard = Color(UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 23/255, green: 21/255, blue: 16/255, alpha: 1)    // #171510
            : UIColor(red: 255/255, green: 255/255, blue: 255/255, alpha: 1) // #FFFFFF
    })
    /// Folder-lid fill: warm beige in light, deep warm brown in dark.
    static let paperLid = Color(UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 33/255, green: 28/255, blue: 18/255, alpha: 1)    // #211C12
            : UIColor(red: 243/255, green: 231/255, blue: 205/255, alpha: 1) // #F3E7CD
    })
    /// Ink: warm near-black text, warm cream in dark.
    static let paperInk = Color(UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 245/255, green: 241/255, blue: 231/255, alpha: 1) // #F5F1E7
            : UIColor(red: 21/255, green: 20/255, blue: 15/255, alpha: 1)    // #15140F
    })
}
