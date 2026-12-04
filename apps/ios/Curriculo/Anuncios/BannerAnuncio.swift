import GoogleMobileAds
import SwiftUI

/**
 Banner adaptativo ancorado (plano, seção 8): largura real da janela, altura reservada antes de carregar
 (sem salto de layout) e espaço fechado se falhar, com nova tentativa depois de 1 min.
 "Large anchored adaptive" em janelas altas; abaixo de 750 pt (iPhone SE, paisagem) usa o adaptativo
 padrão, menor, para não roubar espaço do conteúdo.
 Fica no `.safeAreaInset(edge: .bottom)` de cada aba: acima da tab bar, nunca sobre controles.
 */
struct BannerAnuncio: View {
    @EnvironmentObject private var anuncios: Anuncios
    @Environment(\.textos) private var textos
    @State private var largura: CGFloat = 0
    @State private var falhou = false
    @State private var tentativa = 0

    /// Altura da janela ativa abaixo de 750 pt (considera Split View e rotação).
    private static var janelaBaixa: Bool {
        let cena = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }
        guard let altura = cena?.keyWindow?.bounds.height, altura > 0 else { return false }
        return altura < 750
    }

    var body: some View {
        if anuncios.exibir && !falhou {
            let tamanho = largura > 0
                ? (Self.janelaBaixa ? currentOrientationAnchoredAdaptiveBanner(width: largura) : largeAnchoredAdaptiveBanner(width: largura))
                : AdSizeBanner
            BannerRepresentado(unidade: anuncios.unidadeBanner, tamanho: tamanho, anuncios: anuncios) { falhou = true }
                .id("\(Int(largura))-\(tentativa)")
                .frame(width: tamanho.size.width, height: tamanho.size.height)
                .frame(maxWidth: .infinity)
                // Fundo só na altura do banner (o padrão se estende pela área segura, sob a tab bar).
                .background(Color(uiColor: .systemBackground), ignoresSafeAreaEdges: [])
                .background(GeometryReader { g in Color.clear.onAppear { largura = g.size.width }.onChange(of: g.size.width) { largura = $0 } })
                .accessibilityElement(children: .contain)
                .accessibilityLabel(textos.t("ad.label"))
        } else if falhou {
            Color.clear.frame(height: 0)
                .task(id: tentativa) {
                    try? await Task.sleep(nanoseconds: 60_000_000_000)
                    falhou = false
                    tentativa += 1
                }
        }
    }
}

private struct BannerRepresentado: UIViewRepresentable {
    let unidade: String
    let tamanho: AdSize
    let anuncios: Anuncios
    let aoFalhar: () -> Void

    func makeCoordinator() -> Coordenador { Coordenador(anuncios: anuncios, unidade: unidade, aoFalhar: aoFalhar) }

    func makeUIView(context: Context) -> BannerView {
        let b = BannerView(adSize: tamanho)
        b.adUnitID = unidade
        b.delegate = context.coordinator
        b.load(Request())
        return b
    }

    func updateUIView(_ view: BannerView, context: Context) {}

    static func dismantleUIView(_ view: BannerView, coordinator: Coordenador) { view.delegate = nil }

    @MainActor
    final class Coordenador: NSObject, BannerViewDelegate {
        let anuncios: Anuncios
        let unidade: String
        let aoFalhar: () -> Void

        init(anuncios: Anuncios, unidade: String, aoFalhar: @escaping () -> Void) {
            self.anuncios = anuncios
            self.unidade = unidade
            self.aoFalhar = aoFalhar
        }

        func bannerView(_ bannerView: BannerView, didRecordPaidEventWith value: AdValue) {
            anuncios.registrarPagamento(formato: "banner", posicao: "banner", valor: value)
        }

        func bannerView(_ bannerView: BannerView, didFailToReceiveAdWithError error: Error) {
            print("CurriculoAds: banner: \(error.localizedDescription)")
            aoFalhar()
        }
    }
}
