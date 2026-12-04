import Foundation

/// País escolhido pela pessoa e o perfil de mercado que vale para ele.
public struct Pais: Sendable, Identifiable, Hashable {
    public static let internacional = "INTL"
    public let codigo: String
    public let perfil: Perfil
    public var id: String { codigo }
    public var ehInternacional: Bool { codigo == Self.internacional }
    public static func == (a: Pais, b: Pais) -> Bool { a.codigo == b.codigo }
    public func hash(into h: inout Hasher) { h.combine(codigo) }
}

/**
 A base única (pasta shared/ do repositório, copiada para o bundle como pasta "shared"): perfis, presets, editor e
 textos. O Android lê os mesmos arquivos dos assets (BaseCompartilhada.kt).
 */
public final class BaseCompartilhada: @unchecked Sendable {
    public let pasta: URL
    public let perfisJSON: JSON
    public let presetsJSON: JSON
    public let perfis: [Perfil]
    public let presets: Presets
    public let editor: EditorSpec
    public let paises: [Pais]
    private var cache: [String: Textos] = [:]
    private let trava = NSLock()

    /// `pasta`: a pasta "shared" (no app, `Bundle.main.url(forResource: "shared", withExtension: nil)`).
    public init(pasta: URL) throws {
        self.pasta = pasta
        func dados(_ nome: String) throws -> Data { try Data(contentsOf: pasta.appendingPathComponent(nome)) }
        perfisJSON = try JSON.ler(dados("profiles.json"))
        presetsJSON = try JSON.ler(dados("presets.json"))
        perfis = Perfil.todos(perfisJSON)
        presets = try JSONDecoder().decode(Presets.self, from: dados("presets.json"))
        editor = try JSONDecoder().decode(EditorSpec.self, from: dados("editor.json"))
        let intl = perfis.first { $0.id == "INTL" } ?? perfis[0]
        paises = [Pais(codigo: Pais.internacional, perfil: intl)] + perfis.flatMap { p in p.paises.map { Pais(codigo: $0, perfil: p) } }
    }

    public func perfil(_ id: String?) -> Perfil { perfis.first { $0.id == id } ?? perfis[0] }
    public func preset(_ id: String?) -> Preset { presets.presets.first { $0.id == id } ?? presets.presets[presets.presets.count - 1] }
    public func pais(_ codigo: String?) -> Pais { paises.first { $0.codigo == codigo } ?? paises[0] }

    /// Nome do país no idioma dos `textos` ("Internacional" vem do i18n).
    public func nomePais(_ codigo: String?, _ textos: Textos) -> String {
        guard let codigo, codigo != Pais.internacional else { return textos.t("profile.INTL") }
        return textos.locale.localizedString(forRegionCode: codigo) ?? codigo
    }

    public func nomeIdioma(_ tag: String, em idioma: String) -> String {
        let l = Locale(identifier: idioma)
        let n = l.localizedString(forIdentifier: tag) ?? tag
        return n.prefix(1).uppercased(with: l) + n.dropFirst()
    }

    public func textos(_ tag: String) -> Textos {
        trava.lock()
        defer { trava.unlock() }
        if let t = cache[tag] { return t }
        var ui: [String: JSON] = [:]
        var resume: [String: JSON] = [:]
        for t in Idiomas.cadeia(tag).reversed() {
            guard let d = try? Data(contentsOf: pasta.appendingPathComponent("i18n/\(t).json")), let j = try? JSON.ler(d) else { continue }
            ui.merge(j["ui"]?.objeto ?? [:]) { $1 }
            resume.merge(j["resume"]?.objeto ?? [:]) { $1 }
        }
        let r = Textos(idioma: tag, ui: ui, resume: resume)
        cache[tag] = r
        return r
    }
}
