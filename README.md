# CloudCasino (Fabric 1.21.11)

Casino mit Ingame-Chips. Läuft nur auf dem Server, Spieler brauchen keine Mod.

## Bauen
**Ohne Installation (GitHub):** Neues Repository anlegen, den Inhalt dieses Ordners hochladen
(inklusive `.github`), Tab "Actions" öffnen, nach dem Build `cloudcasino-jar` herunterladen.

**Lokal:** JDK 21 und Gradle 9.2.1 installieren, dann `gradle build`. Jar liegt in `build/libs/`
(die Datei ohne `-sources`).

## Installieren
Fabric-Server 1.21.11, Fabric API und die Jar in `mods/`. Server starten.

## Spiele
Slots (mit Jackpot), Roulette, Blackjack, Mines, Crash, Würfel, Münzwurf, Glücksrad

## Befehle
| Befehl | Wirkung |
|---|---|
| /casino | Menü öffnen |
| /chips | Kontostand |
| /daily | Tagesbonus mit Serie |
| /chipspay <spieler> <menge> | Chips senden |
| /casinotop | Bestenliste |
| /lotto, /lotto kaufen <n> | Lotto |
| /coinflip <spieler> <einsatz> | PvP-Duell |
| /coinflip annehmen / ablehnen | Duell beantworten |
| /casino admin give <spieler> <menge> | Chips geben/nehmen (OP) |
| /casino admin reload | Config neu laden (OP) |

## Einstellungen
`config/cloudcasino.json` wird beim ersten Start erzeugt. Spielerdaten: `world/cloudcasino-data.json`.
- `diamantTausch` (an): Diamanten gegen Chips einzahlen.
- `diamantAuszahlen` (aus): Chips zurück in Diamanten tauschen. Achtung: Startchips und Tagesbonus werden
  dann zu echten Diamanten, auch über Zweitaccounts. Beim Aktivieren am besten `startChips`,
  `tagesBonus` und `serienBonus` auf 0 setzen.

## Hinweis
Chips sind reine Spielwährung. Niemals gegen echtes Geld verkaufen oder auszahlen.
