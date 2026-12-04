import CurriculoKit
import PhotosUI
import SwiftUI

/// O que um campo precisa saber além do próprio valor (igual ao ContextoCampo.kt).
struct ContextoCampo {
    let base: BaseCompartilhada
    let perfil: Perfil
    let preset: Preset
    /// Textos no idioma do currículo: exemplos, verbos, competências comportamentais.
    let textosCurriculo: Textos
    let nomePais: String
    var item: JSON? = nil
}

/// Desenha um campo de shared/editor.json. `valor` é lido do JSON a cada mudança; `aoMudar` grava.
struct CampoEditor: View {
    let spec: CampoSpec
    let valor: JSON?
    let ctx: ContextoCampo
    let aoMudar: (JSON?) -> Void
    @Environment(\.textos) private var textos

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            switch spec.type {
            case "multiline": CampoTexto(spec: spec, valor: valor, aoMudar: aoMudar, linhas: true)
            case "month": CampoData(spec: spec, valor: valor, aoMudar: aoMudar, mes: true)
            case "date": CampoData(spec: spec, valor: valor, aoMudar: aoMudar, mes: false)
            case "bool":
                Toggle(textos.t(spec.label), isOn: Binding(get: { valor?.booleano == true }, set: { aoMudar($0 ? .bool(true) : nil) }))
            case "tristate":
                Picker(textos.t(spec.label), selection: Binding(get: { valor?.booleano.map { $0 ? 1 : 2 } ?? 0 }, set: { aoMudar($0 == 0 ? nil : .bool($0 == 1)) })) {
                    Text(textos.t("common.notSet")).tag(0)
                    Text(textos.t("common.yes")).tag(1)
                    Text(textos.t("common.no")).tag(2)
                }
            case "choice":
                Escolha(spec: spec, valor: valor, aoMudar: aoMudar, opcoes: spec.options.map { ($0, textos.t((spec.optionLabel ?? "") + $0)) })
            case "language":
                Escolha(spec: spec, valor: valor, aoMudar: aoMudar,
                        opcoes: ctx.base.editor.languageCodes.map { ($0, ctx.base.nomeIdioma($0, em: ctx.textosCurriculo.idioma)) }.sorted { $0.1 < $1.1 })
            case "photo": CampoFoto(spec: spec, valor: valor, aoMudar: aoMudar)
            case "bullets": CampoTopicos(spec: spec, valor: valor, ctx: ctx, aoMudar: aoMudar)
            case "tags": CampoEtiquetas(spec: spec, valor: valor, ctx: ctx, aoMudar: aoMudar)
            default: CampoTexto(spec: spec, valor: valor, aoMudar: aoMudar, linhas: false)
            }
            if spec.type == "text", spec.suggestionsFrom == "presetCertificates", valor == nil, !ctx.preset.certificates.isEmpty {
                Fluxo { ForEach(ctx.preset.certificates, id: \.self) { s in Etiqueta(texto: s) { aoMudar(.string(s)) } } }
            }
            if let pf = spec.profileField {
                switch ctx.perfil.campo(pf) {
                case .discouraged: Aviso(texto: textos.t("personal.discouraged", ["country": ctx.nomePais]), forte: true)
                case .recommended where valor == nil: Aviso(texto: textos.t("personal.recommended", ["country": ctx.nomePais]))
                default: EmptyView()
                }
            }
        }
        .padding(.vertical, 4)
    }
}

private struct CampoTexto: View {
    let spec: CampoSpec
    let valor: JSON?
    let aoMudar: (JSON?) -> Void
    let linhas: Bool
    @Environment(\.textos) private var textos

    var body: some View {
        let ligacao = Binding<String>(get: { valor.texto ?? "" }, set: { aoMudar(.string($0)) })
        VStack(alignment: .leading, spacing: 4) {
            Text(textos.t(spec.label) + (spec.required ? " *" : "")).font(.caption).foregroundStyle(.secondary)
            if linhas {
                TextField(spec.hint.map { textos.t($0) } ?? "", text: ligacao, axis: .vertical).lineLimit(4...12)
            } else {
                TextField(spec.hint.map { textos.t($0) } ?? "", text: ligacao)
                    .keyboardType(spec.type == "email" ? .emailAddress : spec.type == "phone" ? .phonePad : spec.type == "url" ? .URL : .default)
                    .textInputAutocapitalization(["email", "url"].contains(spec.type) ? .never : .sentences)
                    .autocorrectionDisabled(["email", "url", "phone"].contains(spec.type))
            }
        }
    }
}

/// Mês (MM/AAAA → "AAAA-MM") ou data (DD/MM/AAAA → "AAAA-MM-DD"). Grava só quando completo ou vazio.
private struct CampoData: View {
    let spec: CampoSpec
    let valor: JSON?
    let aoMudar: (JSON?) -> Void
    let mes: Bool
    @State private var texto = ""
    @Environment(\.textos) private var textos

    private func exibir(_ v: String?) -> String {
        guard let p = v?.split(separator: "-").map(String.init) else { return "" }
        return mes ? [p.count > 1 ? p[1] : nil, p.first].compactMap { $0 }.joined(separator: "/")
            : [p.count > 2 ? p[2] : nil, p.count > 1 ? p[1] : nil, p.first].compactMap { $0 }.joined(separator: "/")
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(textos.t(spec.label)).font(.caption).foregroundStyle(.secondary)
            TextField(mes ? "MM/AAAA" : "DD/MM/AAAA", text: $texto)
                .keyboardType(.numberPad)
                .onAppear { texto = exibir(valor.texto) }
                .onChange(of: texto) { novo in
                    let d = String(novo.filter(\.isNumber).prefix(mes ? 6 : 8))
                    let fmt: String
                    if mes { fmt = d.count > 2 ? "\(d.prefix(2))/\(d.dropFirst(2))" : d }
                    else if d.count > 4 { fmt = "\(d.prefix(2))/\(d.dropFirst(2).prefix(2))/\(d.dropFirst(4))" }
                    else if d.count > 2 { fmt = "\(d.prefix(2))/\(d.dropFirst(2))" }
                    else { fmt = d }
                    if fmt != novo { texto = fmt }
                    if d.isEmpty { aoMudar(nil) }
                    else if mes, d.count == 6, let m = Int(d.prefix(2)), (1...12).contains(m) { aoMudar(.string("\(d.dropFirst(2))-\(d.prefix(2))")) }
                    else if !mes, d.count == 8, let m = Int(d.dropFirst(2).prefix(2)), (1...12).contains(m), let dia = Int(d.prefix(2)), (1...31).contains(dia) {
                        aoMudar(.string("\(d.dropFirst(4))-\(d.dropFirst(2).prefix(2))-\(d.prefix(2))"))
                    }
                }
        }
    }
}

private struct Escolha: View {
    let spec: CampoSpec
    let valor: JSON?
    let aoMudar: (JSON?) -> Void
    let opcoes: [(String, String)]
    @Environment(\.textos) private var textos

    var body: some View {
        Picker(textos.t(spec.label), selection: Binding(get: { valor.texto ?? "" }, set: { aoMudar($0.isEmpty ? nil : .string($0)) })) {
            if !spec.required { Text(textos.t("common.notSet")).tag("") }
            ForEach(opcoes, id: \.0) { Text($0.1).tag($0.0) }
        }
    }
}

/// Foto reduzida para 600 px (JPEG 85) e guardada no próprio JSON como data URL: o backup leva tudo junto.
private struct CampoFoto: View {
    let spec: CampoSpec
    let valor: JSON?
    let aoMudar: (JSON?) -> Void
    @State private var escolha: PhotosPickerItem?
    @Environment(\.textos) private var textos

    private var imagem: UIImage? {
        guard let s = valor.texto, let i = s.range(of: "base64,") else { return nil }
        return Data(base64Encoded: String(s[i.upperBound...])).flatMap(UIImage.init(data:))
    }

    var body: some View {
        HStack(spacing: 12) {
            if let imagem {
                Image(uiImage: imagem).resizable().scaledToFill().frame(width: 72, height: 92).clipShape(RoundedRectangle(cornerRadius: 8))
            }
            VStack(alignment: .leading) {
                Text(textos.t(spec.label))
                HStack {
                    PhotosPicker(textos.t("field.photo.choose"), selection: $escolha, matching: .images)
                    if imagem != nil { Button(textos.t("field.photo.remove"), role: .destructive) { aoMudar(nil) } }
                }
                .buttonStyle(.borderless)
            }
        }
        .onChange(of: escolha) { item in
            Task {
                guard let item, let dados = try? await item.loadTransferable(type: Data.self), let img = UIImage(data: dados) else { return }
                let escala = min(1, 600 / max(img.size.width, img.size.height))
                let tamanho = CGSize(width: img.size.width * escala, height: img.size.height * escala)
                let final = UIGraphicsImageRenderer(size: tamanho).image { _ in img.draw(in: CGRect(origin: .zero, size: tamanho)) }
                if let jpeg = final.jpegData(compressionQuality: 0.85) { aoMudar(.string("data:image/jpeg;base64," + jpeg.base64EncodedString())) }
            }
        }
    }
}

/// Tópicos de conquistas: um campo por linha, mais os exemplos do idioma do currículo para tocar e começar.
private struct CampoTopicos: View {
    let spec: CampoSpec
    let valor: JSON?
    let ctx: ContextoCampo
    let aoMudar: (JSON?) -> Void
    @State private var linhas: [String] = []
    @Environment(\.textos) private var textos

    private func publicar() { aoMudar(.de(linhas.filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty })) }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(textos.t(spec.label)).font(.headline)
            if let h = spec.hint { Text(textos.t(h)).font(.footnote).foregroundStyle(.secondary) }
            ForEach(linhas.indices, id: \.self) { i in
                HStack(alignment: .top) {
                    Text("•")
                    TextField("", text: Binding(get: { linhas.indices.contains(i) ? linhas[i] : "" }, set: { if linhas.indices.contains(i) { linhas[i] = $0; publicar() } }), axis: .vertical)
                        .lineLimit(1...5)
                    Button { linhas.remove(at: i); publicar() } label: { Image(systemName: "trash") }
                        .buttonStyle(.borderless)
                        .accessibilityLabel(textos.t("common.remove"))
                }
            }
            Button { linhas.append("") } label: { Label(textos.t("field.highlight.add"), systemImage: "plus") }
                .buttonStyle(.borderless)
            Fluxo { ForEach(ctx.textosCurriculo.lista("examples"), id: \.self) { s in Etiqueta(texto: s) { linhas.append(s); publicar() } } }
        }
        .onAppear { linhas = valor.textos }
    }
}

/// Etiquetas (competências, tecnologias) com sugestões do preset da área. Toque na etiqueta remove.
private struct CampoEtiquetas: View {
    let spec: CampoSpec
    let valor: JSON?
    let ctx: ContextoCampo
    let aoMudar: (JSON?) -> Void
    @State private var novo = ""
    @Environment(\.textos) private var textos

    private var itens: [String] { valor.textos }

    private func adicionar(_ texto: String) {
        var l = itens
        for p in texto.split(whereSeparator: { ",;\n".contains($0) }).map({ $0.trimmingCharacters(in: .whitespaces) }) where !p.isEmpty {
            if !l.contains(where: { $0.caseInsensitiveCompare(p) == .orderedSame }) { l.append(p) }
        }
        novo = ""
        aoMudar(.de(l))
    }

    private var sugestoes: [String] {
        guard spec.suggestionsFrom == "preset" else { return [] }
        let grupo = ctx.item?["key"].texto
        let fonte: [String]
        switch grupo {
        case "soft": fonte = ctx.textosCurriculo.lista("softSkills")
        case nil: fonte = ctx.preset.skillGroups.flatMap(\.suggestions)
        default: fonte = ctx.preset.skillGroups.first { $0.key == grupo }?.suggestions ?? []
        }
        return Array(fonte.filter { s in !itens.contains { $0.caseInsensitiveCompare(s) == .orderedSame } }.prefix(24))
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(textos.t(spec.label)).font(.headline)
            Fluxo {
                ForEach(itens, id: \.self) { s in
                    Etiqueta(texto: "\(s)  ✕", selecionada: true) { aoMudar(.de(itens.filter { $0 != s })) }
                        .accessibilityHint(textos.t("common.remove"))
                }
            }
            HStack {
                TextField(textos.t("field.skill.add"), text: $novo)
                    .onSubmit { adicionar(novo) }
                    .onChange(of: novo) { v in if v.hasSuffix(",") { adicionar(v) } }
                Button { adicionar(novo) } label: { Image(systemName: "plus.circle.fill") }
                    .buttonStyle(.borderless)
                    .accessibilityLabel(textos.t("common.add"))
            }
            if !sugestoes.isEmpty {
                Text(textos.t("field.skill.suggestions")).font(.caption).foregroundStyle(.secondary)
                Fluxo { ForEach(sugestoes, id: \.self) { s in Etiqueta(texto: s) { adicionar(s) } } }
            }
        }
    }
}
