import CurriculoKit
import SwiftUI

/// Prévia (o mesmo motor do PDF), exportação e verificação ATS com comparação de vaga.
struct PreviaTela: View {
    let id: String
    @EnvironmentObject private var modelo: AppModelo
    @EnvironmentObject private var repositorio: RepositorioCurriculos
    @EnvironmentObject private var anuncios: Anuncios
    @Environment(\.textos) private var textos
    @StateObject private var motorHolder = MotorHolder()
    @State private var aba = 0
    @State private var paginas = 1
    @State private var papel = "A4"
    @State private var margem = 16.0
    @State private var ats: ResultadoAts?
    @State private var vaga = ""
    @FocusState private var digitandoVaga: Bool
    @State private var resultadoVaga: ResultadoVaga?
    @State private var ocupado = false
    @State private var arquivo: URL?
    @State private var aviso: String?
    @State private var introPremiado = false
    /// Sem premiado antes do envio, o intersticial fica para a volta do compartilhamento.
    @State private var intersticialNaVolta = true

    private var curriculo: JSON? { repositorio.obter(id) }

    var body: some View {
        let motor = motorHolder.motor(modelo.base)
        VStack(spacing: 0) {
            Picker("", selection: $aba) {
                Text(textos.t("preview.pages", ["n": paginas])).tag(0)
                Text(textos.t("ats.title") + (ats.map { "  \($0.pontuacao)" } ?? "")).tag(1)
            }
            .pickerStyle(.segmented)
            .padding()
            ZStack {
                // A WebView fica sempre na árvore: o PDF sai dela.
                VisaoMotor(motor: motor).opacity(aba == 0 ? 1 : 0)
                if aba == 1 { abaAts(motor) }
            }
            if aba == 0 {
                Button { compartilhar(motor) } label: { Label(textos.t("preview.share"), systemImage: "doc.richtext").frame(maxWidth: .infinity) }
                    .buttonStyle(.borderedProminent).controlSize(.large).padding()
                    .disabled(ocupado)
            }
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .comBanner()
        .navigationTitle(textos.t("editor.preview"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                Button { copiarTexto(motor) } label: { Image(systemName: "doc.on.doc") }.accessibilityLabel(textos.t("preview.copyText"))
            }
        }
        .overlay { if ocupado { ProgressView() } }
        .task(id: curriculo?.atualizadoEm) { await renderizar(motor) }
        .onAppear { modelo.metricas.tela("previa") }
        .sheet(item: Binding(get: { arquivo.map(ArquivoCompartilhado.init) }, set: { arquivo = $0?.url })) { a in
            Compartilhar(itens: [a.url]) {
                arquivo = nil
                // Na volta do compartilhamento: nunca por cima da folha de envio.
                if intersticialNaVolta {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { anuncios.talvezMostrarIntersticial(posicao: "exportar_pdf") }
                }
            }
        }
        .sheet(isPresented: $introPremiado) {
            IntroPremiado(
                aoCancelar: { introPremiado = false; anuncios.cancelouPremiado() },
                aoComecar: {
                    introPremiado = false
                    // Espera a folha fechar antes de apresentar o anúncio.
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { anuncios.mostrarAntesDeCompartilhar { liberado in if liberado { exportar(motor) } } }
                })
            .presentationDetents([.height(260)])
            .interactiveDismissDisabled()
        }
        .alert(aviso ?? "", isPresented: Binding(get: { aviso != nil }, set: { if !$0 { aviso = nil } })) { Button("OK") { aviso = nil } }
    }

    private func renderizar(_ motor: MotorCurriculo) async {
        guard let c = curriculo else { return }
        let r = await motor.chamar("renderizar", motor.payload(c, textosApp: textos, previa: true))
        paginas = Int(r["paginas"]?.inteiro ?? 1)
        papel = r["papel"].texto ?? "A4"
        margem = Double(r["margemMm"].texto ?? "") ?? 16
        ats = ResultadoAts(await motor.chamar("verificar", motor.payload(c, textosApp: textos, previa: true)))
    }

    /// "Ana_Souza_Curriculo.pdf" (sem caracteres que quebram anexos de e-mail).
    private func nomeArquivo(_ c: JSON) -> String {
        let rotulo = modelo.base.textos(Caminho.ler(c, "meta.resumeLanguage").texto ?? "en").t("documentTitle")
        let base = [Caminho.ler(c, "basics.name").texto ?? "", rotulo].filter { !$0.isEmpty }.joined(separator: " ")
        let limpo = base.components(separatedBy: CharacterSet(charactersIn: "\\/:*?\"<>|").union(.whitespacesAndNewlines)).filter { !$0.isEmpty }.joined(separator: "_")
        return String((limpo.isEmpty ? "CV" : limpo).prefix(80))
    }

    /// Compartilhar: premiado antes (com introdução e opção de pular) ou, sem ele, intersticial na volta.
    private func compartilhar(_ motor: MotorCurriculo) {
        guard curriculo != nil, !ocupado else { return }
        if anuncios.premiadoAntesDeCompartilhar() {
            intersticialNaVolta = false
            introPremiado = true
        } else {
            intersticialNaVolta = true
            exportar(motor)
        }
    }

    private func exportar(_ motor: MotorCurriculo) {
        guard let c = curriculo else { return }
        ocupado = true
        Task {
            // Renderiza sem as marcas de quebra da prévia; depois volta à prévia.
            _ = await motor.chamar("renderizar", motor.payload(c, textosApp: textos, previa: false))
            let dados = motor.gerarPdf(papel: papel, margemMm: margem)
            await renderizar(motor)
            ocupado = false
            let pasta = FileManager.default.temporaryDirectory.appendingPathComponent("pdf", isDirectory: true)
            try? FileManager.default.removeItem(at: pasta)
            try? FileManager.default.createDirectory(at: pasta, withIntermediateDirectories: true)
            let url = pasta.appendingPathComponent(nomeArquivo(c) + ".pdf")
            do {
                try dados.write(to: url, options: .atomic)
                modelo.metricas.evento("pdf_exportado", ["perfil": Caminho.ler(c, "meta.country").texto ?? "", "paginas": paginas])
                arquivo = url
            } catch {
                aviso = textos.t("preview.exportFailed")
            }
        }
    }

    private func copiarTexto(_ motor: MotorCurriculo) {
        guard let c = curriculo else { return }
        Task {
            UIPasteboard.general.string = await motor.chamar("texto", motor.payload(c, textosApp: textos, previa: false))["texto"].texto ?? ""
            aviso = textos.t("preview.copied")
            modelo.metricas.evento("texto_copiado")
        }
    }

    @ViewBuilder
    private func abaAts(_ motor: MotorCurriculo) -> some View {
        List {
            if let ats {
                Section {
                    HStack(spacing: 12) {
                        SeloNota(nota: ats.pontuacao)
                        Text(ats.itens.allSatisfy { $0.nivel == "dica" } ? textos.t("ats.allGood") : textos.t("ats.title")).font(.headline)
                    }
                    ForEach(ats.itens) { item in
                        VStack(alignment: .leading, spacing: 2) {
                            Text(textos.t("ats.level.\(item.nivel)")).font(.caption.bold())
                                .foregroundStyle(item.nivel == "erro" ? Color.red : item.nivel == "aviso" ? Color.orange : Color.accentColor)
                            Text(item.texto)
                        }
                    }
                }
            }
            Section {
                Text(textos.t("ats.job.hint")).font(.footnote).foregroundStyle(.secondary)
                TextField("", text: $vaga, axis: .vertical).lineLimit(5...12).focused($digitandoVaga)
                    .autocorrectionDisabled().textInputAutocapitalization(.never)
                Button(textos.t("ats.job.compare")) {
                    guard let c = curriculo else { return }
                    digitandoVaga = false  // o teclado sai e o resultado aparece logo abaixo
                    Task {
                        let r = ResultadoVaga(await motor.chamar("compararVaga", motor.payload(c, textosApp: textos, previa: true, vaga: vaga)))
                        resultadoVaga = r
                        modelo.metricas.evento("vaga_comparada", ["percentual": r.percentual])
                    }
                }
                .disabled(vaga.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                if let r = resultadoVaga {
                    Text(textos.t("ats.job.match", ["n": r.percentual])).font(.headline).foregroundStyle(corNota(r.percentual))
                    if !r.faltando.isEmpty {
                        Text(textos.t("ats.job.missing")).font(.subheadline.bold())
                        Fluxo { ForEach(r.faltando, id: \.self) { Etiqueta(texto: $0) {} } }
                    }
                    if !r.presentes.isEmpty {
                        Text(textos.t("ats.job.present")).font(.subheadline.bold())
                        Fluxo { ForEach(r.presentes, id: \.self) { Etiqueta(texto: "✓ \($0)") {} } }
                    }
                }
            } header: { Text(textos.t("ats.job.title")) }
        }
    }
}

/// Mantém um motor por tela de prévia (criado uma vez, mesmo com o corpo da View sendo recalculado).
@MainActor
final class MotorHolder: ObservableObject {
    private var m: MotorCurriculo?
    func motor(_ base: BaseCompartilhada) -> MotorCurriculo {
        if let m { return m }
        let novo = MotorCurriculo(base: base)
        m = novo
        return novo
    }
}

/// Introdução do premiado (política do formato): diz o que vem e o que se ganha, conta 3 s e deixa cancelar.
private struct IntroPremiado: View {
    let aoCancelar: () -> Void
    let aoComecar: () -> Void
    @Environment(\.textos) private var textos
    @State private var restante = 3
    @State private var terminou = false

    var body: some View {
        VStack(spacing: 16) {
            Text(textos.t("ads.share.title")).font(.title3.bold()).multilineTextAlignment(.center)
            Text(textos.t("ads.share.body", ["n": restante])).foregroundStyle(.secondary).multilineTextAlignment(.center)
            HStack {
                Button(textos.t("common.cancel")) { fim(aoCancelar) }.buttonStyle(.bordered)
                Button(textos.t("ads.share.watch")) { fim(aoComecar) }.buttonStyle(.borderedProminent)
            }
            .controlSize(.large)
        }
        .padding(24)
        .task {
            while restante > 0 {
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                restante -= 1
            }
            fim(aoComecar)
        }
    }

    /// Uma ação só (o contador e o toque não disparam duas vezes).
    private func fim(_ acao: () -> Void) {
        guard !terminou else { return }
        terminou = true
        acao()
    }
}
