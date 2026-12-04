#!/usr/bin/env python3
"""Capturas reais do app Android (build debug no emulador), uma série por versão de textos.
   python3 store/screenshots/capturar.py [chave ...]   → store/screenshots/brutas/<chave>/{1..5}.png
1 prévia · 2 verificação ATS · 3 comparação com a vaga · 4 país/idioma/modelo · 5 visão geral do editor.
Anúncios ficam pausados (livreAte) e a barra de status entra no modo demonstração."""
import json, os, re, subprocess, sys, time, html
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from curriculos import todos

ADB = os.path.expanduser("~/Android/Sdk/platform-tools/adb")
PKG = "com.vinie.curriculumapp.debug"
RAIZ = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
SAIDA = os.path.join(RAIZ, "store/screenshots/brutas")
LOCALE = {"en-US": "en-US", "en-GB": "en-GB", "pt-BR": "pt-BR", "pt-PT": "pt-PT", "es-ES": "es-ES", "es-419": "es-MX", "fr": "fr-FR", "de": "de-DE",
          "it": "it-IT", "nl": "nl-NL", "pl": "pl-PL", "ro": "ro-RO", "ru": "ru-RU", "uk": "uk-UA", "tr": "tr-TR", "ar": "ar-EG", "hi": "hi-IN",
          "id": "id-ID", "vi": "vi-VN", "th": "th-TH", "ja": "ja-JP", "ko": "ko-KR", "zh-Hans": "zh-CN"}
APP = {"en-US": "en", "en-GB": "en", "es-ES": "es", "es-419": "es"}

def adb(*a, entrada=None):
    return subprocess.run([ADB, *a], capture_output=True, input=entrada).stdout
def sh(cmd): return adb("shell", cmd).decode()

def textos_ui(chave):
    tag = APP.get(chave, chave)
    r = {}
    for t in ["en", "pt-BR" if tag == "pt-PT" else None, tag]:
        if t: r.update(json.load(open(os.path.join(RAIZ, "shared/i18n", t + ".json")))["ui"])
    return r

def nos():
    sh("uiautomator dump /sdcard/u.xml >/dev/null")
    x = sh("cat /sdcard/u.xml")
    r = []
    for m in re.finditer(r'<node [^>]*>', x):
        n = m.group(0)
        g = lambda k: html.unescape(re.search(k + r'="([^"]*)"', n).group(1))
        b = list(map(int, re.findall(r"\d+", g("bounds"))))
        r.append({"text": g("text"), "desc": g("content-desc"), "cls": g("class"), "b": b})
    return r

def achar(pred, tentativas=8, rotulo=""):
    for _ in range(tentativas):
        for n in nos():
            if pred(n): return n
        time.sleep(1)
    raise RuntimeError("elemento não encontrado: " + rotulo)

def tocar(n):
    b = n["b"]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}")

def foto(chave, i, espera=1.5):
    time.sleep(espera)
    d = os.path.join(SAIDA, chave); os.makedirs(d, exist_ok=True)
    open(os.path.join(d, f"{i}.png"), "wb").write(adb("exec-out", "screencap", "-p"))

def demo():
    sh("settings put global sysui_demo_allowed 1")
    sh("am broadcast -a com.android.systemui.demo -e command exit"); time.sleep(0.5)
    for c in ["enter", "clock -e hhmm 0941", "battery -e level 100 -e plugged false", "network -e mobile hide -e wifi show -e level 4",
              "notifications -e visible false"]:
        p = c.split(" ", 1); sh(f"am broadcast -a com.android.systemui.demo -e command {p[0]} " + (p[1] if len(p) > 1 else ""))

def preparar(chave, cv):
    sh(f"am force-stop {PKG}")
    agora = int(sh("date +%s").strip()) * 1000
    cv = dict(cv, id=f"loja-{chave}", createdAt=agora - 86400000, updatedAt=agora - 3600000)
    adb("push", "-", "/data/local/tmp/cv.json") if False else None
    open("/tmp/claude-1000/s/929991455312/scratchpad/cv.json", "w").write(json.dumps(cv, ensure_ascii=False))
    adb("push", "/tmp/claude-1000/s/929991455312/scratchpad/cv.json", "/data/local/tmp/cv.json")
    prefs = f"<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <int name=\"sessoes\" value=\"9\" />\n    <long name=\"livreAte\" value=\"{agora + 86400000}\" />\n</map>\n"
    open("/tmp/claude-1000/s/929991455312/scratchpad/anuncios.xml", "w").write(prefs)
    adb("push", "/tmp/claude-1000/s/929991455312/scratchpad/anuncios.xml", "/data/local/tmp/anuncios.xml")
    sh(f"run-as {PKG} sh -c 'rm -f files/curriculos/*; mkdir -p files/curriculos shared_prefs; cp /data/local/tmp/cv.json files/curriculos/loja-{chave}.json; cp /data/local/tmp/anuncios.xml shared_prefs/anuncios.xml'")
    for _ in range(5):
        sh(f"cmd locale set-app-locales {PKG} --locales {LOCALE[chave]}")
        time.sleep(1)
        if LOCALE[chave] in sh(f"cmd locale get-app-locales {PKG}"): break
    sh(f"am force-stop {PKG}")

def serie(chave, cv, vaga, so_ats=False):
    t = textos_ui(chave)
    demo()
    preparar(chave, cv)
    sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1")
    nome = cv["basics"]["name"]
    achar(lambda n: n["text"] == t["home.title"], 15, "inicio")
    tocar(achar(lambda n: n["text"] == cv["meta"]["title"] or n["text"] == nome, 15, "cartao"))
    achar(lambda n: n["text"] == t["editor.contact"], rotulo="editor")
    if not so_ats: foto(chave, 5)
    if not so_ats:
      tocar(achar(lambda n: n["desc"] == t["editor.settings"], rotulo="botao config"))
      achar(lambda n: n["text"] == t["settings.template"] or n["text"] == t["template." + cv["meta"]["template"]], rotulo="config")
      foto(chave, 4)
      sh("input keyevent 4"); time.sleep(1.5)
    # O FAB "Prévia" nem sempre aparece no dump de acessibilidade: canto inferior do lado do fim da linha.
    sh("input tap " + ("210" if chave == "ar" else "870") + " 2215")
    achar(lambda n: n["text"] == t["preview.share"], 15, "previa")
    if not so_ats: foto(chave, 1, 5)
    else: time.sleep(4)
    tocar(achar(lambda n: n["text"].startswith(t["ats.title"]), rotulo="aba ats"))
    if not so_ats: foto(chave, 2, 3)
    else: time.sleep(2)
    campo = None
    for _ in range(6):
        campo = next((n for n in nos() if n["cls"] == "android.widget.EditText"), None)
        if campo and campo["b"][3] < 2000: break
        sh("input swipe 540 1700 540 900 400"); time.sleep(1)
    tocar(campo); time.sleep(1)
    sh("input text " + vaga.replace(" ", "%s"))
    time.sleep(0.5); sh("input keyevent 4"); time.sleep(1)
    tocar(achar(lambda n: n["text"] == t["ats.job.compare"], rotulo="comparar"))
    time.sleep(2)
    # Título "Comparar com uma vaga" no alto: o resultado (porcentagem e palavras) fica acima do corte da moldura.
    titulo = achar(lambda n: n["text"] == t["ats.job.title"], rotulo="titulo vaga")
    sobe = titulo["b"][1] - 330
    if sobe > 50: sh(f"input swipe 540 {1500 + 0} 540 {1500 - sobe} 900")
    foto(chave, 3, 2)

if __name__ == "__main__":
    tudo = todos()
    args = sys.argv[1:]
    so_ats = "--so-vaga" in args
    chaves = [a for a in args if not a.startswith("--")] or sorted(tudo)
    demo()
    for k in chaves:
        cv, vaga = tudo[k]
        try:
            serie(k, cv, vaga, so_ats); print("ok", k, flush=True)
        except Exception as e:
            print("FALHOU", k, e, flush=True)
