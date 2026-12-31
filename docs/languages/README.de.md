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

**0.9.0** · Exportieren Sie vor dem Update den gesamten Verlauf. Ältere Versionen lesen neue Einträge nicht. Unter ⓘ können Sie nach Updates suchen. Die Fahrzeuganbindung ist experimentell.

[CSV · Import / Export](../CSV.md)

# ChargeXplorer · Laden bis zur Abfahrt

Wann muss der Ladevorgang beginnen, damit der Akku morgens bei 90 % steht? Was kostet das Laden und wie viel Energie kommt im Akku an?

**ChargeXplorer** schlägt Ladestrom und Startverzögerung für das Laden mit Wechselstrom vor. Im Ladeprotokoll können Sie AC- und DC-Ladevorgänge erfassen, Kosten vergleichen und Verluste abschätzen. Für die manuelle Eingabe genügt ein Android-Gerät. Eine Verbindung zum Fahrzeug ist nicht erforderlich.

## Von 70 auf 90 % in zehn Stunden

Welche Stromstärke reicht aus, wenn Sie in zehn Stunden mit 90 statt 70 % losfahren möchten?

![Von 70 auf 90 % in zehn Stunden](../images/plan-de.png)

Bei sofortigem Start dauert das Laden mit **6 A** etwa 9 Stunden und 28 Minuten, mit **8 A** etwa 7 Stunden und 6 Minuten. Die Berechnung geht von 60 kWh Nennkapazität, 98 % SOH und 10 % Ladeverlusten aus.

Geben Sie Akkudaten, Netzparameter, zulässigen Dauerstrom pro Phase und die verfügbaren Ladestufen und Timerwerte ein. **Strom und Timer stellen Sie selbst am Ladegerät ein.** Die App steuert den Ladevorgang nicht und prüft keine Leitungen. Die Berechnung geht von konstanter Leistung aus. Kälte oder sinkende Ladeleistung zum Ende hin können die Dauer verlängern.

## Was hat das Laden gekostet?

Erfassen Sie unter **Laden** Beginn und Ende. Sie können das tatsächliche Datum und die Uhrzeit auch nachträglich eintragen.

- **Mit Zählerständen** geben Sie den Stand vor und nach dem Laden ein. Die Differenz ist die aus dem Netz bezogene Energie.
- **Mit einem Beleg** geben Sie den Tarif und den reinen Energiepreis ohne Parkgebühren oder Zuschläge ein. Bei 0,35 BYN pro kWh entsprechen 11,90 BYN einer Energiemenge von 34 kWh.

## Wo bleiben die 4 kWh?

*Screenshots von ChargeXplorer 0.9.0 unter Android 12L mit Beispieldaten.*

Wählen Sie AC oder DC und den Ladeort. Erfassen Sie zu Hause beide Zählerstände und möglichst auch die abgegebene Energie der Ladestation. An öffentlichen Stationen zählen die kWh auf dem Beleg. Netzverluste bleiben dort unbekannt.

![Ladeart wählen](../images/types-de.png)

Der Hauszähler erfasst 40 kWh. Die Station liefert 38 kWh, der Akku nimmt laut Fahrzeug 36 kWh auf. Bis zum Ausgang der Station gehen 2 kWh verloren, danach weitere 2 kWh. Insgesamt sind das 4 kWh oder 10 % des Netzbezugs.

![Ladebilanz](../images/losses-de.png)

Warum weicht die zweite Spalte ab? Bei 60 kWh Nennkapazität und 98 % SOH ergibt der Anstieg von 20 auf 80 % SOC geschätzte 35,28 kWh. Vergleichen Sie den Wert mit der Fahrzeugmessung. Die Prozentwerte beziehen sich jeweils auf die zugeführte Energie der Stufe.

**Verlauf · Bearbeiten**

Korrigieren Sie im Verlauf einen Messwert und vergleichen Sie die Ergebnisse vor dem Speichern. Filtern Sie nach Ladeart oder Zeitraum und exportieren Sie die Auswahl als CSV. Die Importvorschau zeigt, wie viele Duplikate übersprungen werden.

![Ladeverlauf mit AC- und DC-Vorgängen](../images/history-de.png)

Unter **Verlauf** können Sie nach Wechselstrom (AC) und Gleichstrom (DC) filtern. Speichern Sie Tarife für jedes Fahrzeug oder ändern Sie den Preis für einen einzelnen Vorgang.

## Ladeverluste vergleichen

Vergleichen Sie Energieverbrauch und Verluste der ausgewählten Ladevorgänge. Für jede Stufe zählen nur Vorgänge mit den nötigen Messwerten.

![Vergleichen Sie Energieverbrauch und Verluste der ausgewählten Ladevorgänge. Für jede Stufe zählen nur Vorgänge mit den nötigen Messwerten.](../images/analysis-de.png)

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
