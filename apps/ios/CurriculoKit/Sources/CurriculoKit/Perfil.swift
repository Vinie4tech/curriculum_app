import Foundation

/// Estado de um campo no perfil de país (shared/profiles.json).
public enum EstadoCampo: String, Sendable {
    case hidden, discouraged, optional, recommended
    static func de(_ v: String?) -> EstadoCampo { v.flatMap { EstadoCampo(rawValue: $0.lowercased()) } ?? .hidden }
}

/// Perfil de país já mesclado com o "default" (mesma regra do Curriculo.mesclarPerfil no JS e do Perfil.kt).
public struct Perfil: Sendable, Identifiable {
    public let id: String
    public let paises: [String]
    public let bandeira: String
    public let idiomas: [String]
    public let papel: String
    public let modelo: String
    public let maxPaginas: Int
    public let ordemSecoes: [String]
    public let campos: [String: EstadoCampo]
    public let dicas: [String]

    public func campo(_ nome: String) -> EstadoCampo { campos[nome] ?? .hidden }

    public static func todos(_ dados: JSON) -> [Perfil] {
        let base = dados["default"]?.objeto ?? [:]
        return dados["profiles"].lista.compactMap(\.objeto).map { mesclar(base, $0) }
    }

    private static func mesclar(_ base: [String: JSON], _ p: [String: JSON]) -> Perfil {
        func v(_ k: String) -> JSON? { p[k] ?? base[k] }
        let campos = (base["fields"]?.objeto ?? [:]).merging(p["fields"]?.objeto ?? [:]) { $1 }.mapValues { EstadoCampo.de($0.texto) }
        let idiomas = p["languages"].textos
        return Perfil(
            id: p["id"].texto ?? "INTL",
            paises: p["countries"].textos,
            bandeira: p["flag"].texto ?? "🌐",
            idiomas: idiomas.isEmpty ? ["en"] : idiomas,
            papel: v("paper").texto ?? "A4",
            modelo: v("template").texto ?? "classic",
            maxPaginas: Int(v("maxPages")?.inteiro ?? 2),
            ordemSecoes: v("sectionOrder").textos,
            campos: campos,
            dicas: p["tips"].textos
        )
    }
}

/// Mesma regra do Curriculo.ordemSecoes (JS) e do Android: TI põe competências antes da experiência; estudante, formação.
public enum OrdemSecoes {
    public static func calcular(_ base: [String], competenciasPrimeiro: Bool, nivel: String?) -> [String] {
        var o = base
        func antesDe(_ sec: String, _ alvo: String) {
            guard let i = o.firstIndex(of: sec), let j = o.firstIndex(of: alvo), i > j else { return }
            o.remove(at: i)
            o.insert(sec, at: j)
        }
        if competenciasPrimeiro { antesDe("skills", "work") }
        if nivel == "student" { antesDe("education", "work") }
        return o
    }
}
