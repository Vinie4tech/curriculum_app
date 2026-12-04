import CurriculoKit
import SwiftUI

func tituloCurriculo(_ c: JSON, _ textos: Textos) -> String {
    if let t = Caminho.ler(c, "meta.title").texto, !t.isEmpty { return t }
    if let n = Caminho.ler(c, "basics.name").texto, !n.isEmpty { return n }
    return textos.t("home.untitled")
}

struct InicioTela: View {
    @EnvironmentObject private var modelo: AppModelo
    @EnvironmentObject private var repositorio: RepositorioCurriculos
    @EnvironmentObject private var anuncios: Anuncios
    @Environment(\.textos) private var textos
    @State private var excluindo: String?

    /// "🇩🇪 Alemanha · Deutsch · Tabular"
    private func descricao(_ c: JSON) -> String {
        let pais = modelo.base.pais(Caminho.ler(c, "meta.countryCode").texto ?? Caminho.ler(c, "meta.country").texto)
        let idioma = Caminho.ler(c, "meta.resumeLanguage").texto ?? "en"
        let mod = Caminho.ler(c, "meta.template").texto ?? pais.perfil.modelo
        return "\(pais.perfil.bandeira) \(modelo.base.nomePais(pais.codigo, textos)) · \(modelo.base.nomeIdioma(idioma, em: idioma)) · \(textos.t("template.\(mod)"))"
    }

    private func editado(_ c: JSON) -> String {
        let f = DateFormatter()
        f.locale = textos.locale
        f.dateStyle = .medium
        return textos.t("home.edited", ["date": f.string(from: Date(timeIntervalSince1970: Double(c.atualizadoEm) / 1000))])
    }

    var body: some View {
        Group {
            if repositorio.todos.isEmpty {
                VStack(spacing: 16) {
                    Image(systemName: "doc.text").font(.system(size: 64)).foregroundStyle(Color.accentColor)
                    Text(textos.t("home.empty.title")).font(.title2.weight(.semibold)).multilineTextAlignment(.center)
                    Text(textos.t("home.empty.body")).foregroundStyle(.secondary).multilineTextAlignment(.center)
                    Button { modelo.caminho.append(.criar) } label: { Label(textos.t("home.new"), systemImage: "plus") }
                        .buttonStyle(.borderedProminent).controlSize(.large)
                }
                .padding(32)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                List {
                    ForEach(Array(repositorio.todos.enumerated()), id: \.element.idCurriculo) { i, c in
                        NavigationLink(value: Rota.editor(c.idCurriculo)) {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(tituloCurriculo(c, textos)).font(.headline).lineLimit(1)
                                Text(descricao(c)).font(.subheadline).foregroundStyle(.secondary).lineLimit(1)
                                Text(editado(c)).font(.caption).foregroundStyle(.secondary)
                            }
                            .padding(.vertical, 4)
                        }
                        .swipeActions {
                            Button(role: .destructive) { excluindo = c.idCurriculo } label: { Label(textos.t("common.delete"), systemImage: "trash") }
                            Button { repositorio.duplicar(c.idCurriculo, sufixo: textos.t("home.duplicate")) } label: { Label(textos.t("home.duplicate"), systemImage: "doc.on.doc") }
                        }
                        .contextMenu {
                            Button { repositorio.duplicar(c.idCurriculo, sufixo: textos.t("home.duplicate")) } label: { Label(textos.t("home.duplicate"), systemImage: "doc.on.doc") }
                            Button(role: .destructive) { excluindo = c.idCurriculo } label: { Label(textos.t("common.delete"), systemImage: "trash") }
                        }
                        // Um nativo depois do primeiro currículo (ou do único).
                        if i == 0, anuncios.exibir, let n = anuncios.nativo {
                            NativoCartao(anuncio: n, rotulo: textos.t("ad.label"))
                                .listRowInsets(EdgeInsets(top: 8, leading: 16, bottom: 8, trailing: 16))
                                .listRowBackground(Color.clear)
                        }
                    }
                }
            }
        }
        .navigationTitle(textos.t("home.title"))
        .toolbar {
            ToolbarItem(placement: .navigationBarLeading) {
                NavigationLink(value: Rota.ajustes) { Image(systemName: "gearshape") }.accessibilityLabel(textos.t("settings.app"))
            }
            if !repositorio.todos.isEmpty {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button { modelo.caminho.append(.criar) } label: { Image(systemName: "plus") }.accessibilityLabel(textos.t("home.new"))
                }
            }
        }
        // Sem nativo na tela (lista vazia, ainda carregando ou sem preenchimento), o banner cobre o rodapé.
        .comBanner(se: !anuncios.usaNativo || repositorio.todos.isEmpty || anuncios.nativo == nil)
        .onAppear {
            modelo.metricas.tela("inicio")
            anuncios.entrarNaLista()
        }
        .confirmationDialog(textos.t("home.delete.confirm"), isPresented: Binding(get: { excluindo != nil }, set: { if !$0 { excluindo = nil } }), titleVisibility: .visible) {
            Button(textos.t("common.delete"), role: .destructive) { if let id = excluindo { repositorio.excluir(id) }; excluindo = nil }
            Button(textos.t("common.cancel"), role: .cancel) { excluindo = nil }
        }
    }
}
