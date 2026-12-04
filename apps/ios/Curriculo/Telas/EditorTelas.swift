import CurriculoKit
import SwiftUI

private extension View {
    func editorBase() -> some View { navigationBarTitleDisplayMode(.inline) }
}

/// Visão geral: cartão do país com dicas, seções na ordem do PDF e o botão da prévia. Sem anúncios.
struct EditorTela: View {
    let id: String
    @EnvironmentObject private var modelo: AppModelo
    @EnvironmentObject private var repositorio: RepositorioCurriculos
    @Environment(\.textos) private var textos

    var body: some View {
        let m = EditorModelo(base: modelo.base, repositorio: repositorio, id: id)
        if let c = m.curriculo {
            let perfil = m.perfil(c)
            List {
                Section {
                    NavigationLink(value: Rota.config(id)) {
                        VStack(alignment: .leading, spacing: 6) {
                            Text("\(perfil.bandeira) \(m.nomePais(c, textos)) · \(modelo.base.nomeIdioma(m.idiomaCurriculo(c), em: textos.idioma)) · \(textos.t("template." + (Caminho.ler(c, "meta.template").texto ?? perfil.modelo)))")
                                .font(.subheadline.weight(.semibold))
                            ForEach(perfil.dicas.prefix(3), id: \.self) { d in
                                Label(textos.t("tip.\(d)"), systemImage: "lightbulb").font(.footnote).foregroundStyle(.secondary)
                            }
                        }
                        .padding(.vertical, 4)
                    }
                }
                Section {
                    ForEach(m.secoes(c)) { s in
                        NavigationLink(value: Rota.secao(id, s.id)) {
                            Label {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(textos.t(s.title)).font(.body.weight(.semibold))
                                    Text(m.resumo(c, s, textos)).font(.subheadline).foregroundStyle(.secondary).lineLimit(2)
                                }
                            } icon: { Image(systemName: s.icon["ios"] ?? "doc") }
                        }
                    }
                    let faltam = m.secoesParaAdicionar(c)
                    if !faltam.isEmpty {
                        Menu {
                            ForEach(faltam) { s in
                                Button { m.adicionarSecao(s.id); modelo.caminho.append(.secao(id, s.id)) } label: { Label(textos.t(s.title), systemImage: s.icon["ios"] ?? "plus") }
                            }
                        } label: { Label(textos.t("common.add"), systemImage: "plus.circle") }
                    }
                }
            }
            .navigationTitle(tituloCurriculo(c, textos))
            .editorBase()
            .safeAreaInset(edge: .bottom) {
                Button { modelo.caminho.append(.previa(id)) } label: { Label(textos.t("editor.preview"), systemImage: "eye").frame(maxWidth: .infinity) }
                    .buttonStyle(.borderedProminent).controlSize(.large).padding()
                    .background(.bar)
            }
            .comBanner()
            .onAppear { modelo.metricas.tela("editor") }
        }
    }
}

/// Seção de formulário (contato, resumo, dados pessoais…) ou de lista (experiência, formação…).
struct SecaoTela: View {
    let id: String
    let secaoId: String
    @EnvironmentObject private var modelo: AppModelo
    @EnvironmentObject private var repositorio: RepositorioCurriculos
    @Environment(\.textos) private var textos

    var body: some View {
        let m = EditorModelo(base: modelo.base, repositorio: repositorio, id: id)
        if let s = m.secao(secaoId), let c = m.curriculo {
            let ctx = ContextoCampo(base: modelo.base, perfil: m.perfil(c), preset: m.preset(c), textosCurriculo: m.textosCurriculo(c), nomePais: m.nomePais(c, textos))
            Group {
                if !s.lista {
                    Form {
                        ForEach(s.fields.filter { m.campoVisivel($0, c) }) { f in
                            CampoEditor(spec: f, valor: Caminho.ler(c, f.path), ctx: ctx) { m.gravar(f.path, $0) }
                        }
                    }
                } else {
                    let itens = m.itens(c, s)
                    List {
                        ForEach(itens.indices, id: \.self) { i in
                            NavigationLink(value: Rota.item(id, secaoId, i)) {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(m.tituloItem(itens[i], s, textos).isEmpty ? "—" : m.tituloItem(itens[i], s, textos)).font(.body.weight(.medium)).lineLimit(1)
                                    Text(m.subtituloItem(itens[i], s, textos)).font(.subheadline).foregroundStyle(.secondary).lineLimit(2)
                                }
                            }
                        }
                        .onMove { de, para in
                            guard let i = de.first else { return }
                            m.moverItem(s, i, para > i ? para - 1 : para)
                        }
                        .onDelete { ix in ix.sorted(by: >).forEach { m.removerItem(s, $0) } }
                    }
                    .toolbar {
                        ToolbarItem(placement: .navigationBarTrailing) { EditButton() }
                        ToolbarItem(placement: .bottomBar) {
                            Button { modelo.caminho.append(.item(id, secaoId, m.novoItem(s))) } label: { Label(textos.t("common.add"), systemImage: "plus") }
                        }
                    }
                }
            }
            .navigationTitle(textos.t(s.title))
            .editorBase()
            .comBanner()
            .onAppear { modelo.metricas.tela("secao_\(secaoId)") }
        }
    }
}

/// Um item da lista (uma experiência, uma formação…). Item vazio é descartado ao voltar.
struct ItemTela: View {
    let id: String
    let secaoId: String
    let indice: Int
    @EnvironmentObject private var modelo: AppModelo
    @EnvironmentObject private var repositorio: RepositorioCurriculos
    @Environment(\.textos) private var textos
    @Environment(\.dismiss) private var fechar
    @State private var excluindo = false

    var body: some View {
        let m = EditorModelo(base: modelo.base, repositorio: repositorio, id: id)
        if let s = m.secao(secaoId), let c = m.curriculo, m.itens(c, s).indices.contains(indice) {
            let item = m.itens(c, s)[indice]
            let ctx = ContextoCampo(base: modelo.base, perfil: m.perfil(c), preset: m.preset(c), textosCurriculo: m.textosCurriculo(c), nomePais: m.nomePais(c, textos), item: item)
            Form {
                ForEach(s.fields.filter { m.campoVisivel($0, c, item: item) }) { f in
                    CampoEditor(spec: f, valor: Caminho.ler(item, f.path), ctx: ctx) { m.gravarItem(s, indice, f.path, $0) }
                }
                Section { Button(textos.t("common.done")) { fechar() } }
            }
            .navigationTitle(textos.t(s.title))
            .editorBase()
            .comBanner()
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(role: .destructive) { excluindo = true } label: { Image(systemName: "trash") }.accessibilityLabel(textos.t("common.delete"))
                }
            }
            .confirmationDialog(textos.t("common.delete") + "?", isPresented: $excluindo, titleVisibility: .visible) {
                Button(textos.t("common.delete"), role: .destructive) { m.removerItem(s, indice); fechar() }
                Button(textos.t("common.cancel"), role: .cancel) {}
            }
            .onDisappear { m.limparVazios(s) }
        }
    }
}

private let cores = ["#1f4e79", "#0f766e", "#7c2d12", "#5b21b6", "#be123c", "#111827"]

private extension Color {
    init(hex: String) {
        let v = Int(hex.dropFirst(), radix: 16) ?? 0
        self.init(red: Double((v >> 16) & 0xff) / 255, green: Double((v >> 8) & 0xff) / 255, blue: Double(v & 0xff) / 255)
    }
}

/// País, idioma do currículo, modelo, papel e cor. Trocar o país muda as regras do perfil na hora.
struct ConfigTela: View {
    let id: String
    @EnvironmentObject private var modelo: AppModelo
    @EnvironmentObject private var repositorio: RepositorioCurriculos
    @Environment(\.textos) private var textos
    @State private var escolhendoPais = false
    @State private var busca = ""

    var body: some View {
        let m = EditorModelo(base: modelo.base, repositorio: repositorio, id: id)
        if let c = m.curriculo {
            let perfil = m.perfil(c)
            let idioma = m.idiomaCurriculo(c)
            let modeloAtual = Caminho.ler(c, "meta.template").texto ?? perfil.modelo
            Form {
                Section(textos.t("settings.title")) {
                    TextField("", text: Binding(get: { Caminho.ler(c, "meta.title").texto ?? "" }, set: { m.gravar("meta.title", .string($0)) }))
                }
                Section(textos.t("settings.country")) {
                    Button { escolhendoPais = true } label: { Text("\(perfil.bandeira)  \(m.nomePais(c, textos))") }
                }
                Section(textos.t("settings.resumeLanguage")) {
                    Fluxo(espaco: 8) {
                        ForEach(perfil.idiomas + Idiomas.suportados.filter { !perfil.idiomas.contains($0) }, id: \.self) { tag in
                            Etiqueta(texto: modelo.base.nomeIdioma(tag, em: tag), selecionada: tag == idioma, negrito: perfil.idiomas.contains(tag)) { m.gravar("meta.resumeLanguage", .string(tag)) }
                        }
                    }
                    .padding(.vertical, 4)
                }
                Section {
                    Picker(textos.t("settings.template"), selection: Binding(get: { modeloAtual }, set: { m.gravar("meta.template", .string($0)) })) {
                        ForEach(["classic", "modern", "compact", "tabular", "executive"], id: \.self) { Text(textos.t("template.\($0)")).tag($0) }
                    }
                    Picker(textos.t("settings.paper"), selection: Binding(get: { Caminho.ler(c, "meta.paper").texto ?? "" }, set: { m.gravar("meta.paper", $0.isEmpty ? nil : .string($0)) })) {
                        Text(textos.t("settings.paper.auto", ["paper": perfil.papel])).tag("")
                        Text("A4").tag("A4")
                        Text("Letter").tag("Letter")
                    }
                } footer: { Label(textos.t("template.atsSafe"), systemImage: "checkmark.seal").foregroundStyle(.green) }
                if modeloAtual == "modern" {
                    Section(textos.t("settings.accent")) {
                        let acento = Caminho.ler(c, "meta.accent").texto ?? cores[0]
                        HStack(spacing: 14) {
                            ForEach(cores, id: \.self) { hex in
                                Circle().fill(Color(hex: hex)).frame(width: 34, height: 34)
                                    .overlay(Circle().stroke(Color.primary, lineWidth: hex == acento ? 3 : 0))
                                    .onTapGesture { m.gravar("meta.accent", .string(hex)) }
                            }
                        }
                    }
                }
            }
            .navigationTitle(textos.t("editor.settings"))
            .editorBase()
            .comBanner()
            .sheet(isPresented: $escolhendoPais) {
                NavigationStack {
                    let nomes = modelo.base.paises.map { ($0, modelo.base.nomePais($0.codigo, textos)) }
                        .filter { busca.isEmpty || $0.1.localizedCaseInsensitiveContains(busca) }
                        .sorted { $0.0.ehInternacional ? true : $1.0.ehInternacional ? false : $0.1 < $1.1 }
                    List(nomes, id: \.0.codigo) { par in
                        Button { repositorio.editar(id) { mudarPais($0, par.0) }; escolhendoPais = false } label: { Text("\(par.0.perfil.bandeira)  \(par.1)").foregroundStyle(.primary) }
                    }
                    .searchable(text: $busca, prompt: textos.t("common.search"))
                    .navigationTitle(textos.t("settings.country"))
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar { ToolbarItem(placement: .cancellationAction) { Button(textos.t("common.cancel")) { escolhendoPais = false } } }
                }
            }
        }
    }
}

/// Troca de país: perfil, código e modelo padrão do novo perfil; o idioma muda só se o atual não é usual lá.
private func mudarPais(_ c: JSON, _ p: Pais) -> JSON {
    var r = Caminho.gravar(c, "meta.country", .string(p.perfil.id))
    r = Caminho.gravar(r, "meta.countryCode", .string(p.codigo))
    r = Caminho.gravar(r, "meta.template", .string(p.perfil.modelo))
    if let l = Caminho.ler(r, "meta.resumeLanguage").texto, !p.perfil.idiomas.contains(l) { r = Caminho.gravar(r, "meta.resumeLanguage", .string(p.perfil.idiomas[0])) }
    if !p.ehInternacional { r = Caminho.gravar(r, "basics.location.countryCode", .string(p.codigo)) }
    return r
}
