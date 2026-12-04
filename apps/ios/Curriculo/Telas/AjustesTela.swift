import CurriculoKit
import SwiftUI
import UniformTypeIdentifiers

struct AjustesTela: View {
    @EnvironmentObject private var modelo: AppModelo
    @EnvironmentObject private var preferencias: Preferencias
    @EnvironmentObject private var repositorio: RepositorioCurriculos
    @EnvironmentObject private var anuncios: Anuncios
    @Environment(\.textos) private var textos
    @Environment(\.openURL) private var abrir
    @State private var importando = false
    @State private var exportando: URL?
    @State private var aviso: String?

    var body: some View {
        Form {
            Section {
                Picker(textos.t("settings.appLanguage"), selection: $preferencias.idiomaApp) {
                    Text(textos.t("settings.appLanguage.system")).tag("")
                    ForEach(Idiomas.suportados, id: \.self) { Text(modelo.base.nomeIdioma($0, em: $0)).tag($0) }
                }
                Picker(textos.t("settings.appearance"), selection: $preferencias.aparencia) {
                    ForEach(Aparencia.allCases, id: \.self) { Text(textos.t("appearance.\($0.chave)")).tag($0) }
                }
            }
            Section {
                Button { exportarBackup() } label: { Label(textos.t("settings.backup.export"), systemImage: "square.and.arrow.up") }
                Button { importando = true } label: { Label(textos.t("settings.backup.import"), systemImage: "square.and.arrow.down") }
            }
            if anuncios.ofereceSemAnuncios {
                Section {
                    if let ate = anuncios.livreAte, ate > Date() {
                        Label(textos.t("ads.free.active", ["time": ate.formatted(date: .omitted, time: .shortened)]), systemImage: "nosign")
                    } else {
                        VStack(alignment: .leading, spacing: 8) {
                            Label(textos.t("ads.free.title"), systemImage: "nosign").font(.headline)
                            Text(textos.t("ads.free.body")).font(.subheadline).foregroundStyle(.secondary)
                            Button(textos.t("ads.free.watch")) {
                                anuncios.assistirParaFicarSemAnuncios { ok in aviso = textos.t(ok ? "ads.free.done" : "ads.free.unavailable") }
                            }
                            .buttonStyle(.borderedProminent)
                        }
                        .padding(.vertical, 4)
                    }
                }
            }
            Section {
                if anuncios.exigeOpcoesPrivacidade {
                    Button { Task { await anuncios.mostrarOpcoesPrivacidade() } } label: { Label(textos.t("settings.privacy"), systemImage: "hand.raised") }
                }
                Button {
                    if let u = URL(string: "itms-apps://itunes.apple.com/app/id6476445274?action=write-review") { abrir(u) }
                } label: { Label(textos.t("settings.rate"), systemImage: "star") }
                Label {
                    VStack(alignment: .leading) {
                        Text(textos.t("settings.dataLocal"))
                        Text(textos.t("settings.version", ["v": ConfigApp.atual.versao])).font(.caption).foregroundStyle(.secondary)
                    }
                } icon: { Image(systemName: "lock") }
            }
        }
        .navigationTitle(textos.t("settings.app"))
        .comBanner()
        .onAppear { modelo.metricas.tela("ajustes") }
        .fileImporter(isPresented: $importando, allowedContentTypes: [.json, .plainText, .data]) { r in
            guard case .success(let url) = r else { return }
            let acesso = url.startAccessingSecurityScopedResource()
            defer { if acesso { url.stopAccessingSecurityScopedResource() } }
            let n = (try? Data(contentsOf: url)).map { repositorio.importar($0) } ?? 0
            aviso = n > 0 ? textos.t("settings.backup.done", ["n": n]) : textos.t("settings.backup.failed")
        }
        .sheet(item: Binding(get: { exportando.map(ArquivoCompartilhado.init) }, set: { exportando = $0?.url })) { a in
            Compartilhar(itens: [a.url]) { exportando = nil }
        }
        .alert(aviso ?? "", isPresented: Binding(get: { aviso != nil }, set: { if !$0 { aviso = nil } })) {
            Button("OK") { aviso = nil }
        }
    }

    private func exportarBackup() {
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("curriculos-backup.json")
        try? repositorio.backup().write(to: url, options: .atomic)
        exportando = url
    }
}

struct ArquivoCompartilhado: Identifiable {
    let url: URL
    var id: String { url.path }
}
