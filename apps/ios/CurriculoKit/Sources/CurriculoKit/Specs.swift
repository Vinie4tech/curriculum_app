import Foundation

public struct GrupoSugestao: Decodable, Sendable {
    public let key: String
    public let suggestions: [String]
    enum CodingKeys: String, CodingKey { case key, suggestions }
    public init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        key = try c.decode(String.self, forKey: .key)
        suggestions = try c.decodeIfPresent([String].self, forKey: .suggestions) ?? []
    }
}

/// Preset de área (shared/presets.json).
public struct Preset: Decodable, Sendable, Identifiable {
    public let id: String
    public let icon: [String: String]
    public let skillsFirst: Bool
    public let sections: [String]
    public let skillGroups: [GrupoSugestao]
    public let certificates: [String]
    enum CodingKeys: String, CodingKey { case id, icon, skillsFirst, sections, skillGroups, certificates }
    public init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        icon = try c.decodeIfPresent([String: String].self, forKey: .icon) ?? [:]
        skillsFirst = try c.decodeIfPresent(Bool.self, forKey: .skillsFirst) ?? false
        sections = try c.decodeIfPresent([String].self, forKey: .sections) ?? []
        skillGroups = try c.decodeIfPresent([GrupoSugestao].self, forKey: .skillGroups) ?? []
        certificates = try c.decodeIfPresent([String].self, forKey: .certificates) ?? []
    }
}

public struct Presets: Decodable, Sendable {
    public let presets: [Preset]
    public let levels: [String]
}

/// shared/editor.json: os formulários que o editor desenha (iguais no Android).
public struct EditorSpec: Decodable, Sendable {
    public let sections: [SecaoSpec]
    public let languageCodes: [String]
}

public struct SecaoSpec: Decodable, Sendable, Identifiable, Hashable {
    public let id: String
    public let title: String
    public let kind: String
    public let path: String?
    public let optional: Bool
    public let icon: [String: String]
    public let itemTitle: String?
    public let itemSubtitle: String?
    public let itemDates: [String]
    public let fields: [CampoSpec]
    public var lista: Bool { kind == "list" }

    enum CodingKeys: String, CodingKey { case id, title, kind, path, optional, icon, itemTitle, itemSubtitle, itemDates, fields }
    public init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        title = try c.decode(String.self, forKey: .title)
        kind = try c.decode(String.self, forKey: .kind)
        path = try c.decodeIfPresent(String.self, forKey: .path)
        optional = try c.decodeIfPresent(Bool.self, forKey: .optional) ?? false
        icon = try c.decodeIfPresent([String: String].self, forKey: .icon) ?? [:]
        itemTitle = try c.decodeIfPresent(String.self, forKey: .itemTitle)
        itemSubtitle = try c.decodeIfPresent(String.self, forKey: .itemSubtitle)
        itemDates = try c.decodeIfPresent([String].self, forKey: .itemDates) ?? []
        fields = try c.decodeIfPresent([CampoSpec].self, forKey: .fields) ?? []
    }
    public static func == (a: SecaoSpec, b: SecaoSpec) -> Bool { a.id == b.id }
    public func hash(into h: inout Hasher) { h.combine(id) }
}

public struct CampoSpec: Decodable, Sendable, Identifiable {
    public let path: String
    public let label: String
    public let type: String
    public let hint: String?
    public let required: Bool
    public let profileField: String?
    public let presets: [String]
    public let hiddenWhen: String?
    public let options: [String]
    public let optionLabel: String?
    public let suggestionsFrom: String?
    public var id: String { path }

    enum CodingKeys: String, CodingKey { case path, label, type, hint, required, profileField, presets, hiddenWhen, options, optionLabel, suggestionsFrom }
    public init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        path = try c.decode(String.self, forKey: .path)
        label = try c.decode(String.self, forKey: .label)
        type = try c.decodeIfPresent(String.self, forKey: .type) ?? "text"
        hint = try c.decodeIfPresent(String.self, forKey: .hint)
        required = try c.decodeIfPresent(Bool.self, forKey: .required) ?? false
        profileField = try c.decodeIfPresent(String.self, forKey: .profileField)
        presets = try c.decodeIfPresent([String].self, forKey: .presets) ?? []
        hiddenWhen = try c.decodeIfPresent(String.self, forKey: .hiddenWhen)
        options = try c.decodeIfPresent([String].self, forKey: .options) ?? []
        optionLabel = try c.decodeIfPresent(String.self, forKey: .optionLabel)
        suggestionsFrom = try c.decodeIfPresent(String.self, forKey: .suggestionsFrom)
    }
}
