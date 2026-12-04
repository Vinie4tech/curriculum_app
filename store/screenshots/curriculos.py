"""Currículos fictícios das capturas de loja, um por versão de textos (store/textos). Nomes e empresas inventados.
'vaga': palavras da vaga digitadas na comparação (só ASCII: o adb não digita outros caracteres)."""
import json, os

def cv(lang, pais, cc, area, nivel, modelo, nome, cargo, email, tel, cidade, resumo, empregos, formacao, habilidades, idiomas, vaga, extra=None):
    w = []
    for e in empregos:
        emp, pos, loc, ini, fim, hs = e
        it = {"name": emp, "position": pos, "location": loc, "startDate": ini, "highlights": hs}
        if fim: it["endDate"] = fim
        else: it["current"] = True
        w.append(it)
    d = {
        "schemaVersion": "1.0",
        "meta": {"title": cargo, "resumeLanguage": lang, "country": pais, "countryCode": cc, "area": area, "level": nivel, "template": modelo, "showPhoto": False},
        "basics": {"name": nome, "headline": cargo, "email": email, "phone": tel, "location": {"city": cidade, "countryCode": cc},
                   "profiles": [{"network": "LinkedIn", "url": "https://linkedin.com/in/" + email.split("@")[0].replace(".", "")}], "summary": resumo},
        "work": w,
        "education": [{"institution": i, "studyType": t, "area": a, "startDate": s, "endDate": f} for i, t, a, s, f in formacao],
        "skills": [{"name": n, "keywords": k} for n, k in habilidades],
        "languages": [{"language": l, "fluency": f} for l, f in idiomas],
    }
    if extra: d.update(extra)
    return d, vaga

C = {}
C["en-GB"] = cv("en", "GB", "GB", "sales", "mid", "modern", "Sophie Clarke", "Digital Marketing Manager", "sophie.clarke@example.co.uk", "+44 7700 900123", "London",
  "Digital marketing manager with 7 years in e-commerce. Plans and runs paid, SEO and email campaigns that grow revenue while cutting acquisition cost.",
  [("Brightwell Retail Ltd", "Digital Marketing Manager", "London", "2021-02", None, ["Grew online revenue by 46% in two years through SEO and paid search.", "Cut cost per acquisition by 28% by rebuilding the PPC account structure."]),
   ("Northgate Media", "Marketing Executive", "Manchester", "2017-09", "2021-01", ["Launched an email programme reaching 120,000 subscribers with a 31% open rate."])],
  [("University of Leeds", "BA (Hons)", "Marketing", "2014-09", "2017-06")],
  [("Marketing", ["SEO", "PPC", "Email marketing", "Content strategy"]), ("Tools", ["Google Analytics", "HubSpot", "Google Ads", "Excel"])],
  [("en", "native"), ("fr", "B1")], "SEO PPC HubSpot Excel Email Looker")
C["es-ES"] = cv("es", "ES", "ES", "health", "mid", "classic", "Lucía Martín García", "Enfermera de Urgencias", "lucia.martin@ejemplo.es", "+34 612 345 678", "Madrid",
  "Enfermera con 8 años de experiencia en urgencias y cuidados intensivos. Acostumbrada a trabajar bajo presión, con triaje y coordinación de equipos.",
  [("Hospital Universitario La Paz", "Enfermera de Urgencias", "Madrid", "2019-05", None, ["Triaje de más de 60 pacientes por turno con el sistema Manchester.", "Formación de 12 enfermeras nuevas en el protocolo de código ictus."]),
   ("Hospital Clínico San Carlos", "Enfermera UCI", "Madrid", "2016-06", "2019-04", ["Atención a pacientes críticos con ventilación mecánica y monitorización avanzada."])],
  [("Universidad Complutense de Madrid", "Grado", "Enfermería", "2012-09", "2016-06")],
  [("Clínicas", ["Urgencias", "UCI", "Triaje", "Soporte vital avanzado"]), ("Herramientas", ["SAP", "Selene", "Excel"])],
  [("es", "native"), ("en", "B2")], "UCI Triaje SAP Excel Urgencias BLS", {"personal": {"drivingLicense": "B"}})
C["es-419"] = cv("es", "LATAM", "MX", "it", "mid", "modern", "Diego Ramírez Torres", "Analista de Datos", "diego.ramirez@ejemplo.mx", "+52 55 1234 5678", "Ciudad de México",
  "Analista de datos con 5 años de experiencia en retail y finanzas. Convierto datos en tableros y decisiones claras para negocio.",
  [("Grupo Comercial Andina", "Analista de Datos Sr.", "Ciudad de México", "2021-03", None, ["Automaticé 40 reportes semanales con Python y SQL, ahorrando 25 horas al mes.", "Creé tableros en Power BI usados por 200 gerentes de tienda."]),
   ("Banco Horizonte", "Analista de Datos", "Monterrey", "2019-01", "2021-02", ["Modelo de riesgo que redujo la morosidad en 12%."])],
  [("Instituto Tecnológico de Monterrey", "Licenciatura", "Ingeniería Industrial", "2014-08", "2018-12")],
  [("Datos", ["SQL", "Python", "Power BI", "Excel"]), ("Métodos", ["ETL", "Estadística", "Pronósticos"])],
  [("es", "native"), ("en", "C1")], "SQL Python Power BI Excel ETL Azure")
C["fr"] = cv("fr", "FR", "FR", "admin", "mid", "classic", "Camille Laurent", "Comptable", "camille.laurent@exemple.fr", "+33 6 12 34 56 78", "Lyon",
  "Comptable avec 6 ans d’expérience en cabinet et en entreprise. Rigoureuse, je gère la clôture mensuelle, la TVA et le reporting.",
  [("Dumont & Associés", "Comptable confirmée", "Lyon", "2020-09", None, ["Gestion d’un portefeuille de 45 clients PME, de la saisie au bilan.", "Clôture mensuelle réduite de 8 à 5 jours grâce à de nouvelles procédures."]),
   ("Groupe Valmy", "Assistante comptable", "Villeurbanne", "2018-07", "2020-08", ["Rapprochements bancaires et déclarations de TVA mensuelles."])],
  [("Université Lyon 3", "Master", "Comptabilité, contrôle, audit", "2016-09", "2018-06")],
  [("Comptabilité", ["Clôture", "TVA", "Consolidation", "IFRS"]), ("Outils", ["Sage", "Cegid", "SAP", "Excel"])],
  [("fr", "native"), ("en", "B2")], "Sage SAP Excel Cegid IFRS Qlik")
C["it"] = cv("it", "IT", "IT", "it", "mid", "modern", "Marco Rossi", "Sviluppatore Web Full Stack", "marco.rossi@esempio.it", "+39 333 123 4567", "Milano",
  "Sviluppatore full stack con 6 anni di esperienza su applicazioni web per e-commerce e servizi finanziari.",
  [("Lumina Digital S.r.l.", "Sviluppatore Full Stack", "Milano", "2020-04", None, ["Migrazione del frontend a React e TypeScript: tempi di caricamento -40%.", "Sviluppo di API in Node.js usate da 300.000 utenti al mese."]),
   ("Fintech Lab S.p.A.", "Sviluppatore Web", "Torino", "2018-02", "2020-03", ["Realizzazione dell’area clienti per l’home banking."])],
  [("Politecnico di Milano", "Laurea magistrale", "Ingegneria Informatica", "2015-09", "2017-12")],
  [("Linguaggi", ["JavaScript", "TypeScript", "SQL"]), ("Framework", ["React", "Node.js", "Docker"])],
  [("it", "native"), ("en", "C1")], "React TypeScript Docker JavaScript SQL AWS")
C["nl"] = cv("nl", "NL", "NL", "logistics", "mid", "tabular", "Sanne de Vries", "Logistiek Planner", "sanne.devries@voorbeeld.nl", "+31 6 12345678", "Rotterdam",
  "Logistiek planner met 7 jaar ervaring in warehousing en transport. Ik zorg voor een efficiënte planning en tevreden klanten.",
  [("Havenstad Logistics B.V.", "Senior Logistiek Planner", "Rotterdam", "2020-01", None, ["Planning van 180 vrachten per week voor 25 klanten.", "Leegrijden met 15% verlaagd door slimmere routeplanning."]),
   ("Van Dijk Distributie", "Planner Warehouse", "Breda", "2017-05", "2019-12", ["Invoering van een nieuw WMS in samenwerking met IT."])],
  [("Hogeschool Rotterdam", "Bachelor", "Logistiek Management", "2013-09", "2017-06")],
  [("Logistiek", ["Transportplanning", "Voorraadbeheer", "Lean"]), ("Systemen", ["SAP", "WMS", "Excel"])],
  [("nl", "native"), ("en", "C1"), ("de", "B1")], "SAP WMS Excel Lean TMS")
C["pl"] = cv("pl", "PL", "PL", "it", "mid", "classic", "Katarzyna Nowak", "Testerka Oprogramowania", "katarzyna.nowak@przyklad.pl", "+48 512 345 678", "Kraków",
  "Testerka z 5-letnim doświadczeniem w testach manualnych i automatycznych aplikacji webowych i mobilnych.",
  [("Wisła Software Sp. z o.o.", "Starsza Testerka QA", "Kraków", "2021-01", None, ["Automatyzacja 600 testów regresyjnych w Selenium i Javie.", "Skrócenie cyklu wydania z 3 do 1 tygodnia."]),
   ("Polmedia S.A.", "Testerka Manualna", "Katowice", "2019-03", "2020-12", ["Testy aplikacji bankowej na iOS i Androida."])],
  [("AGH w Krakowie", "Inżynier", "Informatyka", "2015-10", "2019-02")],
  [("Testowanie", ["Selenium", "Java", "SQL", "Postman"]), ("Narzędzia", ["Jira", "Git", "Jenkins"])],
  [("pl", "native"), ("en", "B2")], "Selenium Java Jira SQL Postman Git Cypress")
C["ro"] = cv("ro", "RO", "RO", "admin", "mid", "classic", "Andrei Popescu", "Contabil", "andrei.popescu@exemplu.ro", "+40 722 123 456", "București",
  "Contabil cu 6 ani de experiență în contabilitate financiară și raportare pentru companii de servicii și producție.",
  [("Carpați Consult SRL", "Contabil Senior", "București", "2020-03", None, ["Coordonarea închiderii lunare pentru 30 de firme clienți.", "Implementarea SAP pentru evidența mijloacelor fixe."]),
   ("Danubius Prod SA", "Contabil", "Ploiești", "2018-06", "2020-02", ["Declarații fiscale și reconcilieri bancare lunare."])],
  [("Academia de Studii Economice", "Licență", "Contabilitate", "2014-10", "2017-07")],
  [("Contabilitate", ["Bilanț", "TVA", "IFRS"]), ("Programe", ["SAP", "Saga", "Excel"])],
  [("ro", "native"), ("en", "B2")], "SAP Excel Saga IFRS Qlik")
C["uk"] = cv("uk", "UA", "UA", "it", "senior", "modern", "Олена Коваленко", "IT Project Manager", "olena.kovalenko@example.ua", "+380 67 123 4567", "Київ",
  "Проєктна менеджерка з 8 роками досвіду в ІТ-аутсорсингу. Веду розподілені команди до 20 осіб за Scrum і Kanban.",
  [("Dnipro Soft", "Senior Project Manager", "Київ", "2020-02", None, ["Запуск 6 продуктів для клієнтів із США та ЄС у строк і бюджет.", "Скоротила час релізу на 30% завдяки впровадженню Kanban."]),
   ("Lviv Code Lab", "Project Manager", "Львів", "2016-09", "2020-01", ["Керування командою з 12 розробників на проєкті e-commerce."])],
  [("КНУ імені Тараса Шевченка", "Магістр", "Економічна кібернетика", "2010-09", "2016-06")],
  [("Управління", ["Scrum", "Kanban", "Agile", "Ризики"]), ("Інструменти", ["Jira", "Confluence", "Miro"])],
  [("uk", "native"), ("en", "C1")], "Jira Scrum Agile Confluence PMP Kanban")
C["tr"] = cv("tr", "TR", "TR", "creative", "mid", "modern", "Elif Yılmaz", "Grafik Tasarımcı", "elif.yilmaz@ornek.com.tr", "+90 532 123 45 67", "İstanbul",
  "Marka kimliği ve dijital kampanyalarda 6 yıllık deneyime sahip grafik tasarımcı.",
  [("Mavi Ajans", "Kıdemli Grafik Tasarımcı", "İstanbul", "2020-05", None, ["15 marka için kurumsal kimlik ve kampanya tasarımı.", "Sosyal medya görsellerinde etkileşimi %35 artırdı."]),
   ("Atlas Yayıncılık", "Grafik Tasarımcı", "Ankara", "2018-02", "2020-04", ["Dergi ve kitap kapaklarının tasarımı."])],
  [("Mimar Sinan Güzel Sanatlar Üniversitesi", "Lisans", "Grafik Tasarım", "2013-09", "2017-06")],
  [("Tasarım", ["Marka kimliği", "Tipografi", "UI tasarımı"]), ("Araçlar", ["Photoshop", "Illustrator", "Figma", "After Effects"])],
  [("tr", "native"), ("en", "B2")], "Photoshop Illustrator Figma Tipografi InDesign")
C["hi"] = cv("hi", "IN", "IN", "it", "mid", "classic", "राहुल शर्मा", "सॉफ्टवेयर इंजीनियर", "rahul.sharma@example.in", "+91 98765 43210", "बेंगलुरु",
  "जावा और क्लाउड में 5 साल के अनुभव वाला सॉफ्टवेयर इंजीनियर। बड़े पैमाने के बैकएंड सिस्टम बनाने में दक्ष।",
  [("नवभारत टेक प्रा. लि.", "सीनियर सॉफ्टवेयर इंजीनियर", "बेंगलुरु", "2021-04", None, ["Spring Boot से 12 माइक्रोसर्विसेज बनाईं, जो रोज़ 20 लाख अनुरोध संभालती हैं।", "AWS पर माइग्रेशन से सर्वर लागत 30% घटाई।"]),
   ("इन्फोसॉल्व सिस्टम्स", "सॉफ्टवेयर इंजीनियर", "पुणे", "2019-07", "2021-03", ["बैंकिंग ऐप के लिए REST API विकसित कीं।"])],
  [("राष्ट्रीय प्रौद्योगिकी संस्थान, त्रिची", "बी.टेक", "कंप्यूटर साइंस", "2015-07", "2019-05")],
  [("तकनीकी", ["Java", "Spring Boot", "SQL", "REST"]), ("क्लाउड", ["AWS", "Docker", "Kubernetes"])],
  [("hi", "native"), ("en", "C1")], "Java AWS Kubernetes Docker Kafka SQL")
C["id"] = cv("id", "ID", "ID", "admin", "junior", "classic", "Putri Lestari", "Staf Administrasi", "putri.lestari@contoh.co.id", "+62 812 3456 7890", "Jakarta",
  "Staf administrasi dengan 3 tahun pengalaman di bidang keuangan dan operasional kantor. Teliti, cepat belajar, dan terbiasa dengan target.",
  [("PT Nusantara Jaya", "Staf Administrasi Keuangan", "Jakarta", "2022-01", None, ["Mengelola 300 faktur per bulan tanpa keterlambatan pembayaran.", "Membuat laporan bulanan di Excel untuk manajemen."]),
   ("CV Sinar Abadi", "Admin Kantor", "Bekasi", "2020-08", "2021-12", ["Mengatur arsip dan jadwal rapat direksi."])],
  [("Universitas Indonesia", "S1", "Akuntansi", "2016-08", "2020-07")],
  [("Administrasi", ["Pengarsipan", "Faktur", "Laporan keuangan"]), ("Aplikasi", ["Excel", "Word", "Accurate"])],
  [("id", "native"), ("en", "B2")], "Excel Word Accurate Faktur SAP")
C["vi"] = cv("vi", "VN", "VN", "admin", "mid", "classic", "Nguyễn Thị Lan", "Nhân viên Kế toán", "nguyen.thi.lan@vidu.vn", "+84 912 345 678", "TP. Hồ Chí Minh",
  "Kế toán viên với 5 năm kinh nghiệm về kế toán tổng hợp, thuế và báo cáo tài chính cho doanh nghiệp sản xuất.",
  [("Công ty TNHH Sao Việt", "Kế toán tổng hợp", "TP. Hồ Chí Minh", "2021-02", None, ["Lập báo cáo tài chính hằng tháng cho 3 công ty con.", "Rút ngắn thời gian khóa sổ từ 10 xuống 6 ngày."]),
   ("Công ty CP Minh Phát", "Kế toán viên", "Bình Dương", "2019-06", "2021-01", ["Kê khai thuế GTGT và đối chiếu công nợ."])],
  [("Đại học Kinh tế TP. Hồ Chí Minh", "Cử nhân", "Kế toán", "2015-09", "2019-06")],
  [("Chuyên môn", ["Kế toán tổng hợp", "Thuế", "IFRS"]), ("Phần mềm", ["MISA", "Excel", "SAP"])],
  [("vi", "native"), ("en", "B2")], "MISA Excel SAP IFRS Qlik")
C["th"] = cv("th", "TH", "TH", "hospitality", "mid", "classic", "สมชาย ใจดี", "ผู้จัดการแผนกต้อนรับ", "somchai.jaidee@example.co.th", "+66 81 234 5678", "กรุงเทพฯ",
  "ผู้จัดการแผนกต้อนรับที่มีประสบการณ์ในโรงแรมระดับห้าดาว 7 ปี ดูแลทีมและสร้างประสบการณ์ที่ดีให้แขก",
  [("โรงแรมริเวอร์ไซด์ แกรนด์", "ผู้จัดการแผนกต้อนรับ", "กรุงเทพฯ", "2020-06", None, ["ดูแลทีมพนักงานต้อนรับ 18 คน", "เพิ่มคะแนนความพึงพอใจของแขกเป็น 4.8/5"]),
   ("ภูเก็ต บีช รีสอร์ท", "หัวหน้าพนักงานต้อนรับ", "ภูเก็ต", "2017-03", "2020-05", ["ฝึกอบรมพนักงานใหม่ด้านการบริการ"])],
  [("มหาวิทยาลัยกรุงเทพ", "ปริญญาตรี", "การจัดการการโรงแรม", "2012-06", "2016-05")],
  [("การบริการ", ["การต้อนรับ", "การจัดการทีม", "การแก้ปัญหา"]), ("ระบบ", ["Opera PMS", "Excel"])],
  [("th", "native"), ("en", "C1")], "Opera PMS Excel Fidelio")
C["ja"] = cv("ja", "JP", "JP", "sales", "mid", "classic", "佐藤 美咲", "デジタルマーケティング担当", "misaki.sato@example.jp", "090-1234-5678", "東京都",
  "EC企業でのデジタルマーケティング経験6年。データ分析にもとづく広告運用とSEOで売上拡大に貢献。",
  [("株式会社さくらコマース", "マーケティングリーダー", "東京都", "2020-04", None, ["広告運用の見直しで獲得単価を25%削減。", "SEO施策により自然検索流入を1.8倍に拡大。"]),
   ("株式会社みなとメディア", "マーケティング担当", "横浜市", "2017-04", "2020-03", ["メールマガジン会員を8万人まで拡大。"])],
  [("早稲田大学", "学士", "商学部", "2013-04", "2017-03")],
  [("マーケティング", ["SEO", "広告運用", "CRM"]), ("ツール", ["Google Analytics", "SQL", "Excel", "Salesforce"])],
  [("ja", "native"), ("en", "B2")], "SQL Excel Salesforce SEO Tableau CRM")
C["ko"] = cv("ko", "KR", "KR", "it", "mid", "modern", "김민준", "백엔드 개발자", "minjun.kim@example.kr", "010-1234-5678", "서울",
  "자바와 스프링 기반 백엔드 개발 경력 6년. 대규모 트래픽 서비스의 설계와 운영 경험.",
  [("한빛테크 주식회사", "선임 백엔드 개발자", "서울", "2020-03", None, ["일 500만 요청을 처리하는 결제 API 설계 및 개발", "AWS 이전으로 인프라 비용 30% 절감"]),
   ("누리소프트", "백엔드 개발자", "성남", "2018-01", "2020-02", ["쇼핑몰 주문 시스템 개발 및 운영"])],
  [("한양대학교", "학사", "컴퓨터공학", "2011-03", "2017-02")],
  [("개발", ["Java", "Spring", "MySQL", "Redis"]), ("인프라", ["AWS", "Docker", "Kubernetes"])],
  [("ko", "native"), ("en", "B2")], "Java Spring MySQL AWS Kubernetes Kafka")
C["zh-Hans"] = cv("zh-Hans", "CN", "CN", "it", "mid", "modern", "王芳", "产品经理", "wang.fang@example.cn", "+86 138 1234 5678", "上海",
  "6年互联网产品经验，负责电商与支付产品，从需求分析到上线全流程。",
  [("上海星辰科技有限公司", "高级产品经理", "上海", "2020-07", None, ["主导会员体系改版，复购率提升22%。", "带领12人跨部门团队按期上线支付新功能。"]),
   ("杭州云帆网络", "产品经理", "杭州", "2018-07", "2020-06", ["负责移动端商城需求与原型设计。"])],
  [("复旦大学", "硕士", "信息管理", "2015-09", "2018-06")],
  [("产品", ["需求分析", "用户研究", "数据分析"]), ("工具", ["Axure", "Figma", "SQL", "Jira"])],
  [("zh-Hans", "native"), ("en", "C1")], "Axure SQL Jira Figma Python")

AQUI = os.path.dirname(os.path.abspath(__file__))
AMOSTRAS = os.path.join(AQUI, "../../shared/samples")
EXISTENTES = {"en-US": ("mike-us", "B2B Salesforce HubSpot Forecasting Negotiation SaaS"), "pt-BR": ("ana-br", "SAP Excel Power BI Google Workspace Oracle"), "pt-PT": ("joao-pt", "TypeScript React SQL Python AWS Docker Kubernetes"),
              "de": ("lukas-de", "SolidWorks AutoCAD SAP Lean FMEA CATIA"), "ru": ("dmitri-ru", "Go Kotlin PostgreSQL Kafka Kubernetes Docker Terraform"), "ar": ("omar-eg-ar", "Kotlin Java Coroutines Firebase Swift")}

def todos():
    r = dict(C)
    for k, (arq, vaga) in EXISTENTES.items():
        d = json.load(open(os.path.join(AMOSTRAS, arq + ".json")))
        d["basics"].pop("photo", None)
        d["meta"].setdefault("countryCode", d["basics"].get("location", {}).get("countryCode", ""))
        if not vaga:
            asc = [w for s in d.get("skills", []) for w in s.get("keywords", []) if w.isascii()]
            vaga = " ".join(asc[:5] + ["Excel", "Power BI"])
        r[k] = (d, vaga)
    return r

if __name__ == "__main__":
    for k, (d, v) in sorted(todos().items()): print(k, d["meta"]["country"], d["meta"]["resumeLanguage"], d["basics"]["name"], "|", v)
