import Foundation

/// Currículo novo a partir das escolhas do início (país, idioma, área e nível). Igual ao FabricaCurriculo.kt.
public enum FabricaCurriculo {
    public static func novo(pais: Pais, idioma: String, preset: Preset, nivel: String, textosCurriculo: Textos, titulo: String) -> JSON {
        let agora = agoraMs()
        let perfil = pais.perfil
        let modelo: String
        if nivel == "student" || nivel == "junior" { modelo = perfil.modelo == "classic" ? "compact" : perfil.modelo }
        else if nivel == "executive" && perfil.modelo == "classic" { modelo = "executive" }
        else { modelo = perfil.modelo }
        var basics: [String: JSON] = [:]
        if !pais.ehInternacional { basics["location"] = ["countryCode": .string(pais.codigo)] }
        // Grupos de competências da área, já com o nome no idioma do currículo; as sugestões aparecem no editor.
        let grupos: [JSON] = preset.skillGroups.map { g in ["name": .string(textosCurriculo.t("skillGroup.\(g.key)")), "key": .string(g.key)] }
            + [["name": .string(textosCurriculo.t("skillGroup.soft")), "key": "soft"]]
        return [
            "schemaVersion": "1.0",
            "id": .string(UUID().uuidString.lowercased()),
            "createdAt": .int(agora),
            "updatedAt": .int(agora),
            "meta": [
                "title": .string(titulo),
                "resumeLanguage": .string(idioma),
                "country": .string(perfil.id),
                "countryCode": .string(pais.codigo),
                "area": .string(preset.id),
                "level": .string(nivel),
                "template": .string(modelo),
                "showPhoto": .bool(perfil.campo("photo") == .recommended),
            ],
            "basics": .object(basics),
            "skills": .array(grupos),
            "languages": [["language": .string(Idiomas.base(idioma)), "fluency": "native"]],
        ]
    }
}
