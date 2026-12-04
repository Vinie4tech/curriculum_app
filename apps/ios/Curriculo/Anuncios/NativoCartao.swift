import GoogleMobileAds
import SwiftUI
import UIKit

/**
 Anúncio nativo em cartão na lista de currículos (mesmo desenho do Android, vindo do Busão): cabeçalho com ícone,
 selo "Anúncio", título e anunciante; mídia 16:9 e botão de ação. Em telas largas, limitado a 480 pt.
 O SDK cuida do clique e do ícone AdChoices.
 */
struct NativoCartao: UIViewRepresentable {
    let anuncio: NativeAd
    let rotulo: String

    func makeUIView(context: Context) -> VisualCartao { VisualCartao() }

    func updateUIView(_ view: VisualCartao, context: Context) {
        view.mostrar(anuncio, rotulo: rotulo)
    }

    func sizeThatFits(_ proposta: ProposedViewSize, uiView: VisualCartao, context: Context) -> CGSize? {
        let largura = min(proposta.width ?? UIScreen.main.bounds.width, 480)
        let alvo = CGSize(width: largura, height: UIView.layoutFittingCompressedSize.height)
        let altura = uiView.systemLayoutSizeFitting(alvo, withHorizontalFittingPriority: .required, verticalFittingPriority: .fittingSizeLevel).height
        return CGSize(width: largura, height: ceil(altura))
    }
}

final class VisualCartao: NativeAdView {
    private let icone = UIImageView()
    private let selo = PaddingLabel()
    private let titulo = UILabel()
    private let anunciante = UILabel()
    private let midia = MediaView()
    private let acao = UIButton(type: .system)

    override init(frame: CGRect) {
        super.init(frame: frame)
        montar()
    }

    required init?(coder: NSCoder) { fatalError("não usado") }

    private func montar() {
        backgroundColor = .secondarySystemGroupedBackground
        layer.cornerRadius = 16
        layer.cornerCurve = .continuous
        clipsToBounds = true

        icone.contentMode = .scaleAspectFill
        icone.clipsToBounds = true
        icone.layer.cornerRadius = 10
        icone.layer.cornerCurve = .continuous
        icone.backgroundColor = .tertiarySystemFill

        selo.font = .preferredFont(forTextStyle: .caption2)
        selo.adjustsFontForContentSizeCategory = true
        selo.textColor = .secondaryLabel
        selo.layer.borderColor = UIColor.separator.cgColor
        selo.layer.borderWidth = 1
        selo.layer.cornerRadius = 4
        selo.setContentHuggingPriority(.required, for: .horizontal)
        selo.setContentCompressionResistancePriority(.required, for: .horizontal)

        titulo.font = UIFontMetrics(forTextStyle: .body).scaledFont(for: .systemFont(ofSize: 17, weight: .medium))
        titulo.adjustsFontForContentSizeCategory = true
        titulo.textColor = .label
        titulo.numberOfLines = 2

        anunciante.font = .preferredFont(forTextStyle: .footnote)
        anunciante.adjustsFontForContentSizeCategory = true
        anunciante.textColor = .secondaryLabel
        anunciante.numberOfLines = 1

        midia.contentMode = .scaleAspectFill
        midia.clipsToBounds = true
        midia.layer.cornerRadius = 12
        midia.layer.cornerCurve = .continuous
        midia.backgroundColor = .tertiarySystemFill

        var estilo = UIButton.Configuration.filled()
        estilo.cornerStyle = .capsule
        estilo.baseBackgroundColor = UIColor(named: "AccentColor")
        estilo.baseForegroundColor = .white
        estilo.contentInsets = NSDirectionalEdgeInsets(top: 12, leading: 16, bottom: 12, trailing: 16)
        estilo.titleTextAttributesTransformer = UIConfigurationTextAttributesTransformer { a in
            var a = a
            a.font = UIFontMetrics(forTextStyle: .body).scaledFont(for: .systemFont(ofSize: 16, weight: .semibold))
            return a
        }
        acao.configuration = estilo
        // O SDK trata o toque: o botão é só visual.
        acao.isUserInteractionEnabled = false

        let linhaTitulo = UIStackView(arrangedSubviews: [selo, titulo])
        linhaTitulo.axis = .horizontal
        linhaTitulo.spacing = 6
        linhaTitulo.alignment = .firstBaseline
        let textosCabecalho = UIStackView(arrangedSubviews: [linhaTitulo, anunciante])
        textosCabecalho.axis = .vertical
        textosCabecalho.spacing = 2
        let cabecalho = UIStackView(arrangedSubviews: [icone, textosCabecalho])
        cabecalho.axis = .horizontal
        cabecalho.spacing = 12
        cabecalho.alignment = .center
        // Cabeçalho com recuo à direita para o ícone AdChoices (canto superior direito).
        cabecalho.isLayoutMarginsRelativeArrangement = true
        cabecalho.directionalLayoutMargins = NSDirectionalEdgeInsets(top: 0, leading: 0, bottom: 0, trailing: 16)

        let coluna = UIStackView(arrangedSubviews: [cabecalho, midia, acao])
        coluna.axis = .vertical
        coluna.spacing = 12
        coluna.translatesAutoresizingMaskIntoConstraints = false
        addSubview(coluna)
        NSLayoutConstraint.activate([
            icone.widthAnchor.constraint(equalToConstant: 40),
            icone.heightAnchor.constraint(equalToConstant: 40),
            midia.heightAnchor.constraint(equalTo: midia.widthAnchor, multiplier: 9.0 / 16.0),
            coluna.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 12),
            coluna.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -12),
            coluna.topAnchor.constraint(equalTo: topAnchor, constant: 12),
            coluna.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -12),
        ])

        headlineView = titulo
        advertiserView = anunciante
        iconView = icone
        mediaView = midia
        callToActionView = acao
    }

    func mostrar(_ anuncio: NativeAd, rotulo: String) {
        guard nativeAd !== anuncio else { return }
        selo.text = rotulo
        titulo.text = anuncio.headline
        anunciante.text = anuncio.advertiser
        anunciante.isHidden = anuncio.advertiser?.isEmpty ?? true
        icone.image = anuncio.icon?.image
        icone.isHidden = anuncio.icon == nil
        midia.mediaContent = anuncio.mediaContent
        midia.isHidden = !(anuncio.mediaContent.hasVideoContent || anuncio.mediaContent.mainImage != nil)
        acao.configuration?.title = anuncio.callToAction
        acao.isHidden = anuncio.callToAction == nil
        // Por último: registra os assets na visualização (exigência do SDK).
        nativeAd = anuncio
        accessibilityLabel = [rotulo, anuncio.headline, anuncio.advertiser].compactMap { $0 }.joined(separator: ", ")
    }
}

/// Selo "Anúncio" com respiro interno.
final class PaddingLabel: UILabel {
    override func drawText(in rect: CGRect) { super.drawText(in: rect.insetBy(dx: 4, dy: 1)) }
    override var intrinsicContentSize: CGSize {
        let s = super.intrinsicContentSize
        return CGSize(width: s.width + 8, height: s.height + 2)
    }
}
