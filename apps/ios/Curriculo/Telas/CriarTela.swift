import CurriculoKit
import SwiftUI

/// País → idioma do currículo → área → nível (4 toques), igual ao CriarTela.kt.
struct CriarTela: View {
    @EnvironmentObject private var modelo: AppModelo
    @EnvironmentObject private var repositorio: RepositorioCurriculos
    @Environment(\.textos) private var textos
    @State private var passo = 0
    @State private var pais: Pais?
    @State private var idioma: String?
    @State private var area: String?
    @State private var nivel: String?
    @State private var busca = ""

    private let titulos = ["new.country.title", "new.language.title", "new.area.title", "new.level.title"]

    /// Países ordenados pelo nome no idioma do app; o do aparelho e o "Internacional" no topo.
    private var paises: [Pais] {
        let local = Locale.current.region?.identifier
        let nomes = Dictionary(uniqueKeysWithValues: modelo.base.paises.map { ($0.codigo, modelo.base.nomePais($0.codigo, textos)) })
        let todos = modelo.base.paises.sorted { a, b in
            func peso(_ p: Pais) -> Int { p.codigo == local ? 0 : p.ehInternacional ? 1 : 2 }
            if peso(a) != peso(b) { return peso(a) < peso(b) }
            return (nomes[a.codigo] ?? "").compare(nomes[b.codigo] ?? "", locale: textos.locale) == .orderedAscending
        }
        let b = busca.trimmingCharacters(in: .whitespaces)
        guard !b.isEmpty else { return todos }
        return todos.filter { (nomes[$0.codigo] ?? "").localizedCaseInsensitiveContains(b) || $0.codigo.caseInsensitiveCompare(b) == .orderedSame }
    }

    var body: some View {
        VStack(spacing: 0) {
            ProgressView(value: Double(passo + 1), total: 4).padding(.horizontal)
            switch passo {
            case 0:
                List(paises) { p in
                    Button {
                        pais = p
                        idioma = p.perfil.idiomas.first
                        passo = 1
                    } label: {
                        HStack(spacing: 14) {
                            Text(p.ehInternacional ? "🌐" : bandeira(p.codigo)).font(.title2)
                            Text(modelo.base.nomePais(p.codigo, textos)).foregroundStyle(.primary)
                        }
                    }
                }
                .searchable(text: $busca, placement: .navigationBarDrawer(displayMode: .always), prompt: textos.t("common.search"))
            case 1:
                if let p = pais {
                    let recomendados = p.perfil.idiomas
                    ScrollView {
                        VStack(alignment: .leading, spacing: 16) {
                            Text(textos.t("new.language.hint", ["country": modelo.base.nomePais(p.codigo, textos),
                                                                "languages": recomendados.map { modelo.base.nomeIdioma($0, em: textos.idioma) }.joined(separator: ", ")]))
                            Fluxo(espaco: 8) {
                                ForEach(recomendados + Idiomas.suportados.filter { !recomendados.contains($0) }, id: \.self) { tag in
                                    Etiqueta(texto: modelo.base.nomeIdioma(tag, em: tag), selecionada: idioma == tag, negrito: recomendados.contains(tag)) { idioma = tag }
                                }
                            }
                        }
                        .padding()
                    }
                    Button { passo = 2 } label: { Text(textos.t("common.next")).frame(maxWidth: .infinity) }
                        .buttonStyle(.borderedProminent).controlSize(.large).padding()
                }
            case 2:
                ScrollView {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 12)], spacing: 12) {
                        ForEach(modelo.base.presets.presets) { preset in
                            Button { area = preset.id; passo = 3 } label: {
                                VStack(spacing: 8) {
                                    Image(systemName: preset.icon["ios"] ?? "briefcase").font(.largeTitle).foregroundStyle(Color.accentColor)
                                    Text(textos.t("area.\(preset.id)")).font(.subheadline.weight(.medium)).multilineTextAlignment(.center).foregroundStyle(.primary)
                                }
                                .frame(maxWidth: .infinity, minHeight: 110)
                                .padding(8)
                                .background(Color(uiColor: .secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 14))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding()
                }
                .background(Color(uiColor: .systemGroupedBackground))
            default:
                List(modelo.base.presets.levels, id: \.self) { n in
                    Button { nivel = n } label: {
                        HStack {
                            Text(textos.t("level.\(n)")).foregroundStyle(.primary)
                            Spacer()
                            if nivel == n { Image(systemName: "checkmark").foregroundStyle(Color.accentColor) }
                        }
                    }
                }
                Button { criar() } label: { Text(textos.t("new.create")).frame(maxWidth: .infinity) }
                    .buttonStyle(.borderedProminent).controlSize(.large).padding()
                    .disabled(nivel == nil)
            }
        }
        .comBanner()
        .navigationTitle(textos.t(titulos[passo]))
        .navigationBarTitleDisplayMode(.inline)
        .navigationBarBackButtonHidden(passo > 0)
        .toolbar {
            if passo > 0 {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button { passo -= 1 } label: { Image(systemName: "chevron.backward") }.accessibilityLabel(textos.t("common.back"))
                }
            }
        }
        .onAppear { modelo.metricas.tela("criar") }
    }

    private func criar() {
        guard let pais, let idioma, let area, let nivel else { return }
        let preset = modelo.base.preset(area)
        let titulo = "\(textos.t("area.\(area)")) · \(modelo.base.nomePais(pais.codigo, textos))"
        let c = repositorio.salvar(FabricaCurriculo.novo(pais: pais, idioma: idioma, preset: preset, nivel: nivel, textosCurriculo: modelo.base.textos(idioma), titulo: titulo))
        modelo.metricas.evento("curriculo_criado", ["pais": pais.codigo, "perfil": pais.perfil.id, "idioma": idioma, "area": area, "nivel": nivel])
        // Troca a criação pelo editor (voltar leva à lista).
        modelo.caminho = [.editor(c.idCurriculo)]
    }
}

/// Bandeira do país pelo código ISO (indicadores regionais).
func bandeira(_ codigo: String) -> String {
    guard codigo.count == 2 else { return "🌐" }
    return String(String.UnicodeScalarView(codigo.uppercased().unicodeScalars.compactMap { Unicode.Scalar(127397 + $0.value) }))
}
