<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="../../app/branding/ChargeXplorer-on-dark.png">
    <img src="../../app/branding/ChargeXplorer-on-light.png" alt="ChargeXplorer von VantoPlus" width="535">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/VantoPlus/ChargeXplorer/releases"><img src="../images/download-de.svg" width="365" alt="ChargeXplorer herunterladen 0.9.0"></a><br>
  <strong>Public Preview · Ab Android 8.0 · APK</strong><br>
  9 Sprachen · Offline nutzbar · <a href="../../LICENSE">MIT-Lizenz</a>
</p>

🌐 [English](../../README.md) · **Deutsch** · [Français](README.fr.md) · [Español](README.es.md) · [Português](README.pt.md) · [Русский](README.ru.md) · [简体中文](README.zh.md) · [한국어](README.ko.md) · [日本語](README.ja.md)

[CSV · Import / Export](../CSV.md)

# ChargeXplorer · Laden bis zur Abfahrt

Wann muss der Ladevorgang beginnen, damit der Akku morgens bei 90 % steht? Was kostet das Laden und wie viel Energie kommt im Akku an?

**ChargeXplorer** schlägt Ladestrom und Startverzögerung für das Laden mit Wechselstrom vor. Im Ladeprotokoll können Sie AC- und DC-Ladevorgänge erfassen, Kosten vergleichen und Verluste abschätzen. Für die manuelle Eingabe genügt ein Android-Gerät. Eine Verbindung zum Fahrzeug ist nicht erforderlich.

## Über Nacht von 70 auf 90 %

Bis zur Abfahrt bleiben zehn Stunden. Der Timer erlaubt aber höchstens vier Stunden Verzögerung. Welcher Ladestrom passt dazu?

![Drei Stromstufen mit Startverzögerung und voraussichtlichem Ladeende](../images/plan-de.png)

Im Beispiel empfiehlt ChargeXplorer **10 A und vier Stunden Verzögerung**. Der Ladevorgang dauert 5 Stunden und 34 Minuten. Bis zur Abfahrt bleiben 26 Minuten.

Die benachbarten Stromstufen zeigen zwei Alternativen. Mit 8 A und drei Stunden Verzögerung endet der Ladevorgang drei Minuten vor der Abfahrt. Mit 12 A und vier Stunden Verzögerung bleiben 1 Stunde und 22 Minuten Reserve.

Geben Sie Akkudaten, Netzparameter, zulässigen Dauerstrom pro Phase und die verfügbaren Ladestufen und Timerwerte ein. **Strom und Timer stellen Sie selbst am Ladegerät ein.** Die App steuert den Ladevorgang nicht und prüft keine Leitungen. Die Berechnung geht von konstanter Leistung aus. Kälte oder sinkende Ladeleistung zum Ende hin können die Dauer verlängern.

## Was hat das Laden gekostet?

Erfassen Sie unter **Laden** Beginn und Ende. Sie können das tatsächliche Datum und die Uhrzeit auch nachträglich eintragen.

- **Mit Zählerständen** geben Sie den Stand vor und nach dem Laden ein. Die Differenz ist die aus dem Netz bezogene Energie.
- **Mit einem Beleg** geben Sie den Tarif und den reinen Energiepreis ohne Parkgebühren oder Zuschläge ein. Bei 0,35 BYN pro kWh entsprechen 11,90 BYN einer Energiemenge von 34 kWh.

| Ladeverlauf | Details zum Ladevorgang |
|:---:|:---:|
| ![Ladeverlauf](../images/history-de.png) | ![Details zum Ladevorgang](../images/session-de.png) |

Unter **Verlauf** können Sie nach Wechselstrom (AC) und Gleichstrom (DC) filtern. Speichern Sie Tarife für jedes Fahrzeug oder ändern Sie den Preis für einen einzelnen Vorgang.

## Wie viel Energie kam im Akku an?

Öffnen Sie einen Eintrag, um Netzbezug und Energiezuwachs im Akku zu vergleichen. Fehlen direkte Messwerte, schätzt die App den Zuwachs anhand der Änderung des Ladezustands (SOC), der Nennkapazität und des Gesundheitszustands (SOH).

Am 25. Dezember zeigte der Zähler einen Verbrauch von **39,26 kWh**. Im Akku kamen geschätzt **35,14 kWh** an. Die Differenz betrug rund **4,12 kWh** oder **10,5 %** des Netzbezugs. Bei 0,35 BYN pro kWh kostete das Laden **13,74 BYN**.

Einzelne Ladevorgänge lassen sich als CSV für die Tabellenkalkulation exportieren.

## Ladeverluste vergleichen

Unter **Analyse** können Sie die Verluste nach anfänglichem Ladezustand, Außentemperatur oder Ladedauer vergleichen. Jeder Punkt steht für einen Ladevorgang. AC und DC werden getrennt dargestellt.

![Geschätzte Verluste abgeschlossener AC- und DC-Ladevorgänge](../images/analysis-de.png)

*Die Abbildungen zeigen Beispieldaten und fiktive Tarife.*

## Erste Schritte

1. Laden Sie die APK unter [Releases](https://github.com/VantoPlus/ChargeXplorer/releases) herunter und installieren Sie sie ab Android 8.0.
2. Wählen Sie beim ersten Start **Settings → Language → Deutsch**.
3. Legen Sie unter Einstellungen Fahrzeug, Währung und Tarife fest. Die Währung dient als Bezeichnung. Beträge werden nicht umgerechnet.
4. Öffnen Sie **Strom berechnen** für die Planung oder **Laden** für einen neuen Eintrag.

## Daten und Berechtigungen

Profile und Verlauf bleiben auf Ihrem Gerät. Über optionale Benachrichtigungen gelangen Sie zum laufenden Ladevorgang. Der Netzwerkzugriff dient dem optionalen Auslesen von Messwerten über lokales ADB.

**ADB ist experimentell.** Nutzen Sie es nur bei geparktem Fahrzeug und mit Zustimmung des Eigentümers. Die Kompatibilität mit bestimmten Modellen und Firmwareversionen ist noch nicht bestätigt.

Prüfen Sie CSV-Dateien und Diagnoseberichte vor der Weitergabe. Sie können Kilometerstände, Ladeverlauf, Zahlungen und Gerätedaten enthalten. Ab Android 10 kann beim Erstellen eines Berichts automatisch eine Kopie im Downloadordner gespeichert werden.

---

[Build und Tests](../../README.md#build-and-test) · [MIT-Lizenz](../../LICENSE) · [Nutzungsbedingungen für Grafiken](../../app/BRANDING.md) · **VantoPlus**
