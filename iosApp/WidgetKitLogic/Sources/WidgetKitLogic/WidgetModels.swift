import Foundation

// MARK: - РњРѕРґРµР»Рё РІРёРґР¶РµС‚Р° (Р·РµСЂРєР°Р»Рѕ WidgetPayload РёР· shared)
//
// Р¤Р°Р№Р» РЅР°РјРµСЂРµРЅРЅРѕ Р·Р°РІРёСЃРёС‚ С‚РѕР»СЊРєРѕ РѕС‚ Foundation: С‚Рµ Р¶Рµ РёСЃС…РѕРґРЅРёРєРё РїРѕРґРєР»СЋС‡РµРЅС‹
// Рє SwiftPM-РїР°РєРµС‚Сѓ WidgetKitLogic, РіРґРµ РЅР° РЅРёС… РіРѕРЅСЏСЋС‚СЃСЏ unit-С‚РµСЃС‚С‹. Р’СЃС‘, С‡С‚Рѕ
// С‚СЏРЅРµС‚ SwiftUI РёР»Рё WidgetKit, Р¶РёРІС‘С‚ РІ РґСЂСѓРіРёС… С„Р°Р№Р»Р°С….

/// РџР°СЂР° СЂР°СЃРїРёСЃР°РЅРёСЏ.
///
/// `id` РїСЂРёС…РѕРґРёС‚ РёР· shared (`Lesson.id` вЂ” СЃС‚Р°Р±РёР»СЊРЅС‹Р№ РёРґРµРЅС‚РёС„РёРєР°С‚РѕСЂ С„РёРґР°) Рё
/// РЅСѓР¶РµРЅ РґР»СЏ deep links Рё РґР»СЏ СЂР°Р·Р»РёС‡РµРЅРёСЏ РґРІСѓС… РѕРґРёРЅР°РєРѕРІС‹С… РїР°СЂ РїРѕРґСЂСЏРґ: РїРѕ РўР—
/// (Рї. 5) С‚Р°РєРёРµ РїР°СЂС‹ РѕСЃС‚Р°СЋС‚СЃСЏ СЂР°Р·РЅС‹РјРё Р·Р°РїРёСЃСЏРјРё, РѕР±СЉРµРґРёРЅСЏС‚СЊ РёС… РїРѕ РЅР°Р·РІР°РЅРёСЋ
/// РґРёСЃС†РёРїР»РёРЅС‹ Р·Р°РїСЂРµС‰РµРЅРѕ.
struct WLesson: Decodable, Identifiable, Equatable {
    let id: String
    let date: String      // yyyy-MM-dd
    let bell: Int
    let start: String     // HH:mm
    let end: String
    let subject: String
    let type: String      // Р›Рљ/РџР /Р›РђР‘/Р”Р /Р”РћРџ
    let room: String
    let teacher: String
    /// РЈС‡РµР±РЅС‹Рµ РіСЂСѓРїРїС‹, СѓС‡Р°СЃС‚РІСѓСЋС‰РёРµ РІ РїР°СЂРµ. РџРѕ РЅРёРј СЃС‡РёС‚Р°РµС‚СЃСЏ РёРЅРґРёРєР°С‚РѕСЂ
    /// СЃРѕРІРјРµСЃС‚РЅРѕРіРѕ Р·Р°РЅСЏС‚РёСЏ: РўР— Рї. 5.5 Р·Р°РїСЂРµС‰Р°РµС‚ РІС‹РІРѕРґРёС‚СЊ РµРіРѕ РёР· С‡РёСЃР»Р°
    /// РїСЂРµРїРѕРґР°РІР°С‚РµР»РµР№ РёР»Рё РїРѕРІС‚РѕСЂРѕРІ РїР°СЂ.
    let groups: [String]

    init(
        id: String,
        date: String,
        bell: Int,
        start: String,
        end: String,
        subject: String,
        type: String,
        room: String,
        teacher: String,
        groups: [String] = []
    ) {
        self.id = id
        self.date = date
        self.bell = bell
        self.start = start
        self.end = end
        self.subject = subject
        self.type = type
        self.room = room
        self.teacher = teacher
        self.groups = groups
    }

    /// РџРѕР»Рµ `id` РІ JSON РјРѕР¶РµС‚ РѕС‚СЃСѓС‚СЃС‚РІРѕРІР°С‚СЊ (СЃС‚Р°СЂС‹Р№ СЃРЅР°РїС€РѕС‚ РІ РєРѕРЅС‚РµР№РЅРµСЂРµ) вЂ”
    /// С‚РѕРіРґР° СЃРёРЅС‚РµР·РёСЂСѓРµРј РєР»СЋС‡ РёР· РґР°С‚С‹, РІСЂРµРјРµРЅРё Рё РЅР°Р·РІР°РЅРёСЏ, С‡С‚РѕР±С‹ РІРёРґР¶РµС‚
    /// РЅРµ РїР°РґР°Р» РЅР° РґРµРєРѕРґРёСЂРѕРІР°РЅРёРё.
    enum CodingKeys: String, CodingKey {
        case id, date, bell, start, end, subject, type, room, teacher, groups
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        date = try c.decode(String.self, forKey: .date)
        bell = try c.decode(Int.self, forKey: .bell)
        start = try c.decode(String.self, forKey: .start)
        end = try c.decode(String.self, forKey: .end)
        subject = try c.decode(String.self, forKey: .subject)
        type = try c.decode(String.self, forKey: .type)
        room = try c.decode(String.self, forKey: .room)
        teacher = try c.decode(String.self, forKey: .teacher)
        groups = (try? c.decode([String].self, forKey: .groups)) ?? []
        id = (try? c.decode(String.self, forKey: .id))
            ?? "\(date)-\(start)-\(subject)"
    }

    /// РљРѕР»РёС‡РµСЃС‚РІРѕ СѓРЅРёРєР°Р»СЊРЅС‹С… СѓС‡РµР±РЅС‹С… РіСЂСѓРїРї РІ РїР°СЂРµ (РўР— Рї. 5.5, 10.3).
    var groupCount: Int { Set(groups).count }

    /// РџРѕРєР°Р·С‹РІР°С‚СЊ Р»Рё РёРЅРґРёРєР°С‚РѕСЂ СЃРѕРІРјРµСЃС‚РЅРѕРіРѕ Р·Р°РЅСЏС‚РёСЏ: С‚РѕР»СЊРєРѕ РµСЃР»Рё РіСЂСѓРїРї
    /// РґРµР№СЃС‚РІРёС‚РµР»СЊРЅРѕ Р±РѕР»СЊС€Рµ РѕРґРЅРѕР№.
    var isShared: Bool { groupCount > 1 }
}

/// РџРѕР»СЊР·РѕРІР°С‚РµР»СЊСЃРєРёР№ С†РІРµС‚ С‚РёРїР° Р·Р°РЅСЏС‚РёСЏ: ARGB РѕР±РµРёС… СЃС…РµРј.
///
/// Р¦РІРµС‚Р° РїСЂРёС…РѕРґСЏС‚ С‡РёСЃР»Р°РјРё РёР· shared, Р° РЅРµ РёРјРµРЅР°РјРё: РІРёРґР¶РµС‚Сѓ РЅРµ РЅСѓР¶РµРЅ РґСѓР±Р»СЊ
/// РїР°Р»РёС‚СЂС‹ РїСЂРёР»РѕР¶РµРЅРёСЏ, Рё РѕРЅ РЅРµ СЃР»РѕРјР°РµС‚СЃСЏ, РµСЃР»Рё РІР°СЂРёР°РЅС‚ С†РІРµС‚Р° РїРµСЂРµРёРјРµРЅСѓСЋС‚.
/// РљР»СЋС‡ РєР°СЂС‚С‹ вЂ” РєРѕСЂРѕС‚РєРёР№ Р±РµР№РґР¶ С‚РёРїР° (`Р›Рљ`/`РџР `/`Р›РђР‘`), С‚РѕС‚ Р¶Рµ, С‡С‚Рѕ РІ
/// `WLesson.type`.
struct WTypeColor: Decodable, Equatable {
    let light: Int
    let dark: Int

    /// Р¦РІРµС‚ РІС‹Р±СЂР°РЅРЅРѕР№ СЃС…РµРјС‹ РІ РІРёРґРµ 0xRRGGBB, РіРѕС‚РѕРІС‹Р№ РґР»СЏ `Color(hex:)`.
    ///
    /// Kotlin `Color.toArgb()` РѕС‚РґР°С‘С‚ Р·РЅР°РєРѕРІС‹Р№ Int, РїРѕСЌС‚РѕРјСѓ Р·РЅР°С‡РµРЅРёСЏ РІСЂРѕРґРµ
    /// `0xFF0284C7` РїСЂРёС…РѕРґСЏС‚ РІ JSON РѕС‚СЂРёС†Р°С‚РµР»СЊРЅС‹РјРё. РњР°СЃРєР° РѕС‚Р±СЂР°СЃС‹РІР°РµС‚ Р·РЅР°РєРѕРІС‹Р№
    /// Р±РёС‚ Рё Р°Р»СЊС„Сѓ: Р°Р»СЊС„Р° РЅРµ РЅСѓР¶РЅР°, РїРѕС‚РѕРјСѓ С‡С‚Рѕ РІРёРґР¶РµС‚ СЃР°Рј СѓРїСЂР°РІР»СЏРµС‚
    /// РїСЂРѕР·СЂР°С‡РЅРѕСЃС‚СЊСЋ Р±РµР№РґР¶Р° (`WidgetPalette.typeBackground`), Р° С†РІРµС‚Р° РІ
    /// РїР°Р»РёС‚СЂРµ РїСЂРёР»РѕР¶РµРЅРёСЏ РЅРµРїСЂРѕР·СЂР°С‡РЅС‹Рµ.
    func rgb(isDark: Bool) -> UInt32 {
        let value = isDark ? dark : light
        return UInt32(bitPattern: Int32(truncatingIfNeeded: value)) & 0xFFFFFF
    }
}

/// Р Р°СЃРїРёСЃР°РЅРёРµ, СЃРѕС…СЂР°РЅС‘РЅРЅРѕРµ РІ РїСЂРёР»РѕР¶РµРЅРёРё (РіСЂСѓРїРїР°, РїСЂРµРїРѕРґР°РІР°С‚РµР»СЊ РёР»Рё Р°СѓРґРёС‚РѕСЂРёСЏ).
struct WTarget: Decodable, Equatable {
    let id: Int
    let title: String
    let typeName: String  // В«Р“СЂСѓРїРїР°В» / В«РџСЂРµРїРѕРґР°РІР°С‚РµР»СЊВ» / В«РђСѓРґРёС‚РѕСЂРёСЏВ»
    let lessons: [WLesson]
}

/// РџРѕР»РЅС‹Р№ СЃРЅР°РїС€РѕС‚ РІ РѕР±С‰РµРј РєРѕРЅС‚РµР№РЅРµСЂРµ.
struct WPayload: Decodable, Equatable {
    let generatedAt: Int64
    let defaultTargetId: Int?
    let targets: [WTarget]
    /// РџРµСЂРµРѕРїСЂРµРґРµР»С‘РЅРЅС‹Рµ РїРѕР»СЊР·РѕРІР°С‚РµР»РµРј С†РІРµС‚Р° С‚РёРїРѕРІ Р·Р°РЅСЏС‚РёР№ (С‚РѕР»СЊРєРѕ РёР·РјРµРЅС‘РЅРЅС‹Рµ).
    /// РџСѓСЃС‚Рѕ вЂ” РІРёРґР¶РµС‚ СЂРёСЃСѓРµС‚ СЃРІРѕСЋ РїР°Р»РёС‚СЂСѓ С‚РёРїРѕРІ.
    let typeColorOverrides: [String: WTypeColor]

    enum CodingKeys: String, CodingKey {
        case generatedAt, defaultTargetId, targets, typeColorOverrides
    }

    /// РЇРІРЅС‹Р№ РґРµРєРѕРґРµСЂ СЂР°РґРё РѕР±СЂР°С‚РЅРѕР№ СЃРѕРІРјРµСЃС‚РёРјРѕСЃС‚Рё: РІ РєРѕРЅС‚РµР№РЅРµСЂРµ РјРѕР¶РµС‚ Р»РµР¶Р°С‚СЊ
    /// СЃРЅР°РїС€РѕС‚ РѕС‚ РїСЂРµРґС‹РґСѓС‰РµР№ РІРµСЂСЃРёРё РїСЂРёР»РѕР¶РµРЅРёСЏ, РіРґРµ `typeColorOverrides` РµС‰С‘
    /// РЅРµС‚. РЎРёРЅС‚РµР·РёСЂРѕРІР°РЅРЅС‹Р№ РєРѕРЅСЃС‚СЂСѓРєС‚РѕСЂ РїРѕС‚СЂРµР±РѕРІР°Р» Р±С‹ РєР»СЋС‡ Рё РІРµСЃСЊ payload
    /// РЅРµ РґРµРєРѕРґРёСЂРѕРІР°Р»СЃСЏ вЂ” РІРёРґР¶РµС‚ РїРѕРєР°Р·Р°Р» Р±С‹ В«РґР°РЅРЅС‹Рµ РЅРµ С‡РёС‚Р°СЋС‚СЃСЏВ» РІРјРµСЃС‚Рѕ
    /// СЂР°СЃРїРёСЃР°РЅРёСЏ.
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        generatedAt = try c.decode(Int64.self, forKey: .generatedAt)
        defaultTargetId = try c.decodeIfPresent(Int.self, forKey: .defaultTargetId)
        targets = try c.decode([WTarget].self, forKey: .targets)
        typeColorOverrides =
            (try? c.decodeIfPresent([String: WTypeColor].self, forKey: .typeColorOverrides)) ?? [:]
    }

    init(
        generatedAt: Int64,
        defaultTargetId: Int?,
        targets: [WTarget],
        typeColorOverrides: [String: WTypeColor] = [:]
    ) {
        self.generatedAt = generatedAt
        self.defaultTargetId = defaultTargetId
        self.targets = targets
        self.typeColorOverrides = typeColorOverrides
    }
}

// MARK: - РЎС‚Р°С‚СѓСЃ Рё РєРѕРЅС‚РµРєСЃС‚ РґРЅСЏ

/// РЎС‚Р°С‚СѓСЃ РїР°СЂС‹. Р¤РѕСЂРјРёСЂСѓРµС‚СЃСЏ Р±РёР·РЅРµСЃ-Р»РѕРіРёРєРѕР№, Р° РЅРµ View: РўР— Рї. 8.3 Р·Р°РїСЂРµС‰Р°РµС‚
/// РЅРµР·Р°РІРёСЃРёРјС‹Р№ РІС‹Р·РѕРІ С‚РµРєСѓС‰РµРіРѕ РІСЂРµРјРµРЅРё РІРЅСѓС‚СЂРё РїСЂРµРґСЃС‚Р°РІР»РµРЅРёСЏ.
enum LessonStatus: Equatable {
    /// РџР°СЂР° РёРґС‘С‚ РїСЂСЏРјРѕ СЃРµР№С‡Р°СЃ.
    case current
    /// Р‘Р»РёР¶Р°Р№С€Р°СЏ РїР°СЂР° РІРїРµСЂРµРґРё (РґР°Р»СЊС€Рµ РїРѕСЂРѕРіР° В«СЃРєРѕСЂРѕВ»).
    case upcoming
    /// Р”Рѕ РЅР°С‡Р°Р»Р° РјРµРЅСЊС€Рµ РїРѕСЂРѕРіР° вЂ” СЃ РѕР±СЂР°С‚РЅС‹Рј РѕС‚СЃС‡С‘С‚РѕРј.
    case soon(minutesUntil: Int)

    var isCurrent: Bool {
        if case .current = self { return true }
        return false
    }

    /// РљРѕСЂРѕС‚РєР°СЏ РјРµС‚РєР° Р±РµР· РѕР±СЂР°С‚РЅРѕРіРѕ РѕС‚СЃС‡С‘С‚Р°. Р•С‘ РІРёРґСЏС‚ РІСЃРµ СЂР°Р·РјРµСЂС‹.
    var shortLabel: String {
        switch self {
        case .current: return "РЎР•Р™Р§РђРЎ"
        case .upcoming: return "Р”РђР›Р•Р•"
        case .soon: return "РЎРљРћР Рћ"
        }
    }

    /// РњРµС‚РєР° СЃ РѕР±СЂР°С‚РЅС‹Рј РѕС‚СЃС‡С‘С‚РѕРј вЂ” С‚РѕР»СЊРєРѕ С‚Р°Рј, РіРґРµ РµСЃС‚СЊ РјРµСЃС‚Рѕ (Medium Рё
    /// РєСЂСѓРїРЅРµРµ, РґРѕРїРѕР»РЅРµРЅРёРµ РІР»Р°РґРµР»СЊС†Р°: РЅР° Small РјРµСЃС‚Рѕ РґРѕСЂРѕР¶Рµ С‚РѕС‡РЅРѕРіРѕ РІСЂРµРјРµРЅРё).
    var countdownLabel: String {
        guard case .soon(let minutes) = self, minutes > 0 else { return shortLabel }
        return minutes == 1 ? "Р§Р•Р Р•Р— 1 РњРРќ" : "Р§Р•Р Р•Р— \(minutes) РњРРќ"
    }
}

/// Р”РµРЅСЊ, Рє РєРѕС‚РѕСЂРѕРјСѓ РѕС‚РЅРѕСЃРёС‚СЃСЏ Р°РєС‚РёРІРЅР°СЏ РїР°СЂР°.
///
/// Р¤РѕСЂРјР°С‚ РїРѕРґРїРёСЃРё РµРґРёРЅС‹Р№ РґР»СЏ РІСЃРµС… СЂР°Р·РјРµСЂРѕРІ Рё РІСЃРµС… Р±СѓРґСѓС‰РёС… РґРЅРµР№:
/// `РџРў, 23 РћРљРў`. РЎРµРіРѕРґРЅСЏ РґР°С‚Р° РЅРµ РїРѕРґРїРёСЃС‹РІР°РµС‚СЃСЏ вЂ” РІРјРµСЃС‚Рѕ РЅРµС‘ СЃС‚Р°С‚СѓСЃ
/// (`РЎР•Р™Р§РђРЎ`/`Р”РђР›Р•Р•`), РїРѕС‚РѕРјСѓ С‡С‚Рѕ РґСѓР±Р»РёСЂРѕРІР°С‚СЊ РґР°С‚Сѓ Р·Р°РїСЂРµС‰РµРЅРѕ.
enum DayContext: Equatable {
    case today
    /// Р—Р°РІС‚СЂР°: С‚Р° Р¶Рµ РєРѕРјРїР°РєС‚РЅР°СЏ РїРѕРґРїРёСЃСЊ, С‡С‚Рѕ Рё Сѓ РѕСЃС‚Р°Р»СЊРЅС‹С… РґРЅРµР№.
    case tomorrow(label: String)
    /// РџРѕСЃР»РµР·Р°РІС‚СЂР°.
    case dayAfterTomorrow(label: String)
    /// Р”Р°Р»СЊС€Рµ.
    case date(label: String)
    case none

    /// РџРѕРґРїРёСЃСЊ СЃ РґР°С‚РѕР№: `РџРў, 23 РћРљРў`. nil вЂ” РїР°СЂР° СЃРµРіРѕРґРЅСЏ.
    var label: String? {
        switch self {
        case .today, .none: return nil
        case .tomorrow(let label), .dayAfterTomorrow(let label), .date(let label):
            return label
        }
    }

    var isFuture: Bool {
        switch self {
        case .today, .none: return false
        case .tomorrow, .dayAfterTomorrow, .date: return true
        }
    }

    var isToday: Bool {
        if case .today = self { return true }
        return false
    }
}

// MARK: - Р’СЂРµРјСЏ

/// Р’СЂРµРјРµРЅРЅР°СЏ Р·РѕРЅР° СѓС‡РµР±РЅРѕРіРѕ СЂР°СЃРїРёСЃР°РЅРёСЏ.
///
/// РџРѕ РўР— (Рї. 23) СЂР°СЃС‡С‘С‚С‹ РёРґСѓС‚ РІ Р·РѕРЅРµ СЂР°СЃРїРёСЃР°РЅРёСЏ, Р° РЅРµ СѓСЃС‚СЂРѕР№СЃС‚РІР°: РёРЅР°С‡Рµ
/// СѓС‡РµР±РЅРѕРµ `14:20` РїСЂРµРІСЂР°С‰Р°Р»РѕСЃСЊ Р±С‹ РІ РґСЂСѓРіРѕРµ РІСЂРµРјСЏ Сѓ СЃС‚СѓРґРµРЅС‚Р° РІ РґСЂСѓРіРѕР№ Р·РѕРЅРµ.
enum ScheduleClock {
    /// Р Р°СЃРїРёСЃР°РЅРёРµ Р РўРЈ РњРР Р­Рђ Р¶РёРІС‘С‚ РїРѕ РјРѕСЃРєРѕРІСЃРєРѕРјСѓ РІСЂРµРјРµРЅРё.
    static let timeZone = TimeZone(identifier: "Europe/Moscow") ?? .current

    /// РљР°Р»РµРЅРґР°СЂСЊ СЂР°СЃРїРёСЃР°РЅРёСЏ: Р·РѕРЅР° Р·Р°С„РёРєСЃРёСЂРѕРІР°РЅР°, Р»РѕРєР°Р»СЊ вЂ” СЂСѓСЃСЃРєР°СЏ (РёРЅС‚РµСЂС„РµР№СЃ
    /// РїСЂРёР»РѕР¶РµРЅРёСЏ СЂСѓСЃСЃРєРѕСЏР·С‹С‡РЅС‹Р№, РїРѕРґРїРёСЃРё РґР°С‚ РґРѕР»Р¶РЅС‹ СЃРѕРІРїР°РґР°С‚СЊ СЃ РЅРёРј).
    static func calendar(timeZone: TimeZone = ScheduleClock.timeZone) -> Calendar {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = timeZone
        cal.locale = Locale(identifier: "ru_RU")
        return cal
    }

    /// Р Р°Р·Р±РѕСЂ В«yyyy-MM-dd HH:mmВ» СЃС‚СЂРѕРіРѕ РІ Р·РѕРЅРµ СЂР°СЃРїРёСЃР°РЅРёСЏ.
    static func parse(date: String, time: String, timeZone: TimeZone = ScheduleClock.timeZone) -> Date? {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = timeZone
        let parts = time.split(separator: ":")
        guard parts.count == 2,
              let hour = Int(parts[0]),
              let minute = Int(parts[1]),
              let day = parseDay(date, calendar: cal) else { return nil }
        return cal.date(
            bySettingHour: hour, minute: minute, second: 0, of: day
        )
    }

    /// РќР°С‡Р°Р»Рѕ СЃСѓС‚РѕРє РґР»СЏ В«yyyy-MM-ddВ».
    static func parseDay(_ text: String, calendar: Calendar) -> Date? {
        let parts = text.split(separator: "-")
        guard parts.count == 3,
              let year = Int(parts[0]),
              let month = Int(parts[1]),
              let day = Int(parts[2]) else { return nil }
        var comps = DateComponents()
        comps.year = year
        comps.month = month
        comps.day = day
        return calendar.date(from: comps)
    }
}

extension WLesson {
    /// РњРѕРјРµРЅС‚ РЅР°С‡Р°Р»Р° РїР°СЂС‹ РІ Р·РѕРЅРµ СЂР°СЃРїРёСЃР°РЅРёСЏ.
    func startDate(timeZone: TimeZone = ScheduleClock.timeZone) -> Date? {
        ScheduleClock.parse(date: date, time: start, timeZone: timeZone)
    }

    /// РњРѕРјРµРЅС‚ РѕРєРѕРЅС‡Р°РЅРёСЏ РїР°СЂС‹. Р•СЃР»Рё РїР°СЂР° Р·Р°РєР°РЅС‡РёРІР°РµС‚СЃСЏ РїРѕСЃР»Рµ РїРѕР»СѓРЅРѕС‡Рё
    /// (РїРµСЂРµС…РѕРґ С‡РµСЂРµР· РїРѕР»РЅРѕС‡СЊ), РєРѕРЅРµС† РїРµСЂРµРЅРѕСЃРёС‚СЃСЏ РЅР° СЃР»РµРґСѓСЋС‰РёРµ СЃСѓС‚РєРё.
    func endDate(timeZone: TimeZone = ScheduleClock.timeZone) -> Date? {
        guard let s = startDate(timeZone: timeZone),
              let e = ScheduleClock.parse(date: date, time: end, timeZone: timeZone) else {
            return nil
        }
        if e < s {
            return ScheduleClock.calendar(timeZone: timeZone).date(byAdding: .day, value: 1, to: e)
        }
        return e
    }

    /// РђСѓРґРёС‚РѕСЂРёСЏ СЃ РєРѕСЂРїСѓСЃРѕРј, РЅР°РїСЂРёРјРµСЂ В«341 (РЎ-20)В». РџСѓСЃС‚Рѕ вЂ” Р°СѓРґРёС‚РѕСЂРёСЏ РЅРµ
    /// СѓРєР°Р·Р°РЅР° (РЎР”Рћ, РґРёСЃС‚Р°РЅС‚): РїРѕ РўР— (Рї. 7) РІРјРµСЃС‚Рѕ РїСѓСЃС‚РѕС‚С‹ РїРѕРєР°Р·С‹РІР°РµРј
    /// РїРѕРЅСЏС‚РЅСѓСЋ РїРѕРґРїРёСЃСЊ, Р° РЅРµ В«вЂ” (вЂ”)В».
    var roomLabel: String {
        room.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// Р“РѕС‚РѕРІР°СЏ РїРѕРґРїРёСЃСЊ Р°СѓРґРёС‚РѕСЂРёРё РґР»СЏ РёРЅС‚РµСЂС„РµР№СЃР°: Р»РёР±Рѕ РЅРѕРјРµСЂ, Р»РёР±Рѕ С‚РµРєСЃС‚
    /// В«РђСѓРґРёС‚РѕСЂРёСЏ СѓС‚РѕС‡РЅСЏРµС‚СЃСЏВ» / В«РћРЅР»Р°Р№РЅВ».
    var roomDisplay: String {
        let trimmed = roomLabel
        if trimmed.isEmpty { return "РђСѓРґРёС‚РѕСЂРёСЏ СѓС‚РѕС‡РЅСЏРµС‚СЃСЏ" }
        // РЎР”Рћ вЂ” Р·Р°РЅСЏС‚РёСЏ РІ РґРёСЃС‚Р°РЅС†РёРѕРЅРЅРѕР№ СЃСЂРµРґРµ; РѕС‚РґРµР»СЊРЅРѕРіРѕ РЅРѕРјРµСЂР° Р°СѓРґРёС‚РѕСЂРёРё РЅРµС‚.
        let lower = trimmed.lowercased()
        if lower.contains("СЃРґРѕ") || lower.contains("РґРёСЃС‚Р°РЅС‚") || lower.contains("РѕРЅР»Р°Р№РЅ") {
            return "РћРЅР»Р°Р№РЅ"
        }
        return trimmed
    }

    /// РўРѕР»СЊРєРѕ РЅРѕРјРµСЂ Р°СѓРґРёС‚РѕСЂРёРё Р±РµР· РєРѕСЂРїСѓСЃР°: В«341 (РЎ-20)В» в†’ В«341В».
    var roomNumber: String {
        let trimmed = roomLabel
        guard !trimmed.isEmpty else { return "" }
        if let paren = trimmed.firstIndex(of: "(") {
            return trimmed[trimmed.startIndex..<paren]
                .trimmingCharacters(in: .whitespaces)
        }
        return trimmed
    }

    /// РўРѕР»СЊРєРѕ РєРѕСЂРїСѓСЃ: В«341 (РЎ-20)В» в†’ В«РЎ-20В».
    var buildingLabel: String {
        let trimmed = roomLabel
        guard let open = trimmed.firstIndex(of: "("),
              let close = trimmed.lastIndex(of: ")"),
              open < close else { return "" }
        return String(trimmed[trimmed.index(after: open)..<close])
            .trimmingCharacters(in: .whitespaces)
    }

    /// Р”РёСЃС‚Р°РЅС†РёРѕРЅРЅРѕРµ Р·Р°РЅСЏС‚РёРµ: РІРјРµСЃС‚Рѕ РЅРѕРјРµСЂР° Р°СѓРґРёС‚РѕСЂРёРё РїРѕРєР°Р·С‹РІР°РµС‚СЃСЏ В«РћРЅР»Р°Р№РЅВ»
    /// (РўР— Рї. 3.3). РћРїСЂРµРґРµР»СЏРµС‚СЃСЏ РїРѕ РґР°РЅРЅС‹Рј С„РёРґР°, Р° РЅРµ РґРѕРіР°РґРєРѕР№.
    var isOnline: Bool {
        let lower = roomLabel.lowercased()
        if lower.isEmpty { return false }
        return lower.contains("СЃРґРѕ") || lower.contains("РґРёСЃС‚Р°РЅС‚") || lower.contains("РѕРЅР»Р°Р№РЅ")
    }

    /// РРЅС‚РµСЂРІР°Р» РѕРґРЅРѕР№ СЃС‚СЂРѕРєРѕР№ СЃ С‚РёРїРѕРіСЂР°С„СЃРєРёРј С‚РёСЂРµ (РўР— Рї. 8.2).
    var timeRange: String {
        "\(start)вЂ“\(end)"
    }

    /// РўРѕС‚ Р¶Рµ РёРЅС‚РµСЂРІР°Р» РІ С„РѕСЂРјРµ РґР»СЏ VoiceOver: В«СЃ 14:20 РґРѕ 15:50В».
    var timeRangeAccessible: String {
        "СЃ \(start) РґРѕ \(end)"
    }

    /// РРјСЏ РїСЂРµРїРѕРґР°РІР°С‚РµР»СЏ РґР»СЏ РїРѕРєР°Р·Р°. РџСѓСЃС‚РѕРµ Р·РЅР°С‡РµРЅРёРµ в†’ nil, С‡С‚РѕР±С‹ РІСЊСЋ РЅРµ
    /// СЂРёСЃРѕРІР°Р»Р° РїСѓСЃС‚СѓСЋ СЃС‚СЂРѕРєСѓ Рё РЅРµ СЂРµР·РµСЂРІРёСЂРѕРІР°Р»Р° РїРѕРґ РЅРµС‘ РјРµСЃС‚Рѕ.
    ///
    /// РЎРѕРєСЂР°С‰РµРЅРёР№ Р·РґРµСЃСЊ РЅРµС‚: РўР— Рї. 5.4 Р·Р°РїСЂРµС‰Р°РµС‚ РЅРµСѓСЃС‚РѕР№С‡РёРІС‹Рµ СЌРІСЂРёСЃС‚РёРєРё,
    /// Р° С„РёРґ СѓР¶Рµ РѕС‚РґР°С‘С‚ РёРјРµРЅР° РІ РїСЂРёРіРѕРґРЅРѕРј РІРёРґРµ.
    var teacherDisplay: String? {
        let trimmed = teacher.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? nil : trimmed
    }

    /// РљРѕСЂРѕС‚РєРѕРµ РЅР°Р·РІР°РЅРёРµ РґРёСЃС†РёРїР»РёРЅС‹ РґР»СЏ РєРѕРјРїР°РєС‚РЅС‹С… СЃС‚СЂРѕРє.
    ///
    /// РЎРѕР±СЃС‚РІРµРЅРЅС‹С… СЃРѕРєСЂР°С‰РµРЅРёР№ РЅРµ РёР·РѕР±СЂРµС‚Р°РµРј (РўР— Рї. 10.2): РµСЃР»Рё С„РёРґ РЅРµ РѕС‚РґР°Р»
    /// РєРѕСЂРѕС‚РєРѕРµ РёРјСЏ, РёСЃРїРѕР»СЊР·СѓРµС‚СЃСЏ РїРѕР»РЅРѕРµ СЃ РѕРіСЂР°РЅРёС‡РµРЅРёРµРј СЃС‚СЂРѕРє.
    var shortSubject: String { subject }

    /// РќР°Р·РІР°РЅРёРµ РґР»СЏ РїРѕРєР°Р·Р° СЃ СѓС‡С‘С‚РѕРј РїРѕР»СЊР·РѕРІР°С‚РµР»СЊСЃРєРѕР№ РЅР°СЃС‚СЂРѕР№РєРё СЃРѕРєСЂР°С‰РµРЅРёСЏ.
    ///
    /// РџСЂР°РІРёР»Рѕ вЂ” СЂРѕРІРЅРѕ С‚Рѕ, С‡С‚Рѕ РІ РєРѕРґРµ СЌРєСЂР°РЅР° СЂР°СЃРїРёСЃР°РЅРёСЏ РїСЂРёР»РѕР¶РµРЅРёСЏ
    /// (`abbreviateSubjectName`): РѕС‚ РєР°Р¶РґРѕРіРѕ СЃР»РѕРІР° Р±РµСЂС‘С‚СЃСЏ РїРµСЂРІР°СЏ Р±СѓРєРІР°
    /// (РґР»СЏ СЃР»РѕРІ РґР»РёРЅРЅРµРµ РґРІСѓС… Р±СѓРєРІ вЂ” Р·Р°РіР»Р°РІРЅР°СЏ, РґР»СЏ РєРѕСЂРѕС‚РєРёС… вЂ” РєР°Рє РµСЃС‚СЊ),
    /// РЅР°Р·РІР°РЅРёСЏ РёР· РѕРґРЅРѕРіРѕ-РґРІСѓС… СЃР»РѕРІ РЅРµ С‚СЂРѕРіР°СЋС‚СЃСЏ (В«Р‘Р°Р·С‹ РґР°РЅРЅС‹С… Рё
    /// СѓРїСЂР°РІР»РµРЅРёРµ РёРјРёВ» в†’ В«Р‘Р”РёРЈРёВ»). Р’РёРґР¶РµС‚ РЅР°СЃР»РµРґСѓРµС‚ РїСЂР°РІРёР»Рѕ РїСЂРёР»РѕР¶РµРЅРёСЏ,
    /// Р° РЅРµ Р·Р°РґР°С‘С‚ СЃРІРѕС‘. Р—РЅР°С‡РµРЅРёРµ РІ СЃРЅР°РїС€РѕС‚ РЅРµ РІС…РѕРґРёС‚: СЃРѕРєСЂР°С‰РµРЅРёРµ вЂ”
    /// РїР°СЂР°РјРµС‚СЂ СЃР°РјРѕРіРѕ РІРёРґР¶РµС‚Р° (В«РР·РјРµРЅРёС‚СЊ РІРёРґР¶РµС‚В»), РЅРµ РіР»РѕР±Р°Р»СЊРЅР°СЏ
    /// РЅР°СЃС‚СЂРѕР№РєР° РїСЂРёР»РѕР¶РµРЅРёСЏ.
    func subjectDisplay(abbreviated: Bool) -> String {
        guard abbreviated else { return subject }
        return Self.abbreviate(subject)
    }

    /// РџРµСЂРІС‹Рµ Р±СѓРєРІС‹ СЃР»РѕРІ РґР»СЏ РЅР°Р·РІР°РЅРёР№ РґР»РёРЅРЅРµРµ РґРІСѓС… СЃР»РѕРІ; РёРЅР°С‡Рµ вЂ” РєР°Рє РµСЃС‚СЊ.
    /// Р Р°Р·Р±РёРІРєР° РїРѕ РїСЂРѕР±РµР»Р°Рј Рё РґРµС„РёСЃР°Рј, РєР°Рє РІ Kotlin-РѕСЂРёРіРёРЅР°Р»Рµ.
    static func abbreviate(_ subject: String) -> String {
        let words = subject
            .split(whereSeparator: { $0 == " " || $0 == "-" })
            .filter { !$0.isEmpty }
        guard words.count > 2 else { return subject }
        return words.map { word in
            word.count > 2
                ? String(word.first!).uppercased()
                : String(word.first!)
        }.joined()
    }
}
/// РљРѕРЅС‚СЂР°СЃС‚РЅС‹Рµ С†РІРµС‚Р° Р±РµР№РґР¶РµР№ С‚РёРїРѕРІ Р·Р°РЅСЏС‚РёР№ вЂ” Р·РµСЂРєР°Р»Рѕ LessonBadgeColors РёР· shared.
/// Р’РёРґР¶РµС‚ РЅРµ Р»РёРЅРєСѓРµС‚ Shared.framework, РїРѕСЌС‚РѕРјСѓ С‚Р°Р±Р»РёС†Р° Р¶РёРІС‘С‚ Р·РґРµСЃСЊ Рё РЅРµ Р·Р°РІРёСЃРёС‚
/// РѕС‚ С‚РµРјС‹ РёРЅС‚РµСЂС„РµР№СЃР° (РєР°Рє Рё РІ РїСЂРёР»РѕР¶РµРЅРёРё).
public enum LessonBadgePalette {
    public static func colors(type: String, dark: Bool) -> (background: UInt32, foreground: UInt32) {
        switch (type, dark) {
        case ("Р›Рљ", true):  return (0x0C4A6E, 0xBAE6FD)
        case ("Р›Рљ", false): return (0xBAE6FD, 0x0369A1)
        case ("РџР ", true):  return (0x14532D, 0xBBF7D0)
        case ("РџР ", false): return (0xBBF7D0, 0x15803D)
        case ("Р›РђР‘", true), ("Р›Р‘", true):  return (0x7C2D12, 0xFED7AA)
        case ("Р›РђР‘", false), ("Р›Р‘", false): return (0xFED7AA, 0xC2410C)
        case ("Р­РљР—", true), ("Р—РђР§", true), ("РљР ", true):  return (0x7F1D1D, 0xFECACA)
        case ("Р­РљР—", false), ("Р—РђР§", false), ("РљР ", false): return (0xFECACA, 0xB91C1C)
        case ("РљРћРќРЎ", true):  return (0x312E81, 0xC7D2FE)
        case ("РљРћРќРЎ", false): return (0xC7D2FE, 0x4338CA)
        case ("РЎР ", true):  return (0x334155, 0xCBD5E1)
        case ("РЎР ", false): return (0xCBD5E1, 0x475569)
        case ("Р”Р ", true):  return (0x581C87, 0xE9D5FF)
        case ("Р”Р ", false): return (0xE9D5FF, 0x7E22CE)
        case ("Р”РћРџ", true):  return (0x831843, 0xFBCFE8)
        case ("Р”РћРџ", false): return (0xFCE7F3, 0xBE185D)
        case ("РЎР’", true):  return (0x4A2F1B, 0xE7C9A9)
        case ("РЎР’", false): return (0xF5E6D8, 0x7C4A1E)
        case ("РњР ", true):  return (0x713F12, 0xFDE68A)
        case ("РњР ", false): return (0xFDE68A, 0xA16207)
        default: return dark ? (0x334155, 0xCBD5E1) : (0xCBD5E1, 0x475569)
        }
    }
}
