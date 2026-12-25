# Go3 Air

Mitteametlik Android TV klient kiireks ja puldisõbralikuks Go3 telekanalite, filmide ja seriaalide vaatamiseks. Rakendus avab viimase kanali, hoiab video telekava all mängimas ning teeb kanalivahetuse võimalikuks nii D-padi, `CH+/CH−` kui ka numbriklahvidega.

> [!IMPORTANT]
> See on sõltumatu kogukonnaprojekt, mitte Go3 ametlik rakendus. Go3 nimi ja teenus kuuluvad nende omanikele. Rakendus eeldab kasutaja enda kehtivat Go3 tellimust ning kasutab Go3 tavapärast seadmesidumist ja ametlikku DRM-litsentsivoogu. DRM-i ega teenuse piiranguid ei eemaldata.

## Ekraanipildid

[![Go3 Airi filmikataloog: suur taustapilt, teose tutvustus ja plakatiread](docs/screenshots/filmid.webp)](docs/screenshots/filmid.webp)

**Filmid suurele ekraanile.** Valitud teose taustapilt ja tutvustus, plakatiread ning puldiga kasutatavad filtrid.

| Filmi detailid | Seriaalide hooajad ja osad |
| :---: | :---: |
| [![Filmi detailvaade: tutvustus, keeleandmed ja vaatamise valikud](docs/screenshots/filmi-detail.webp)](docs/screenshots/filmi-detail.webp) | [![Seriaali detailvaade hooajavaliku ja episoodikaardiga](docs/screenshots/seriaali-osad.webp)](docs/screenshots/seriaali-osad.webp) |
| Vaata, alusta algusest või lisa oma nimekirja. | Vali hooaeg ja jätka sobivast episoodist. |
| **Ühine otsing** | **Telekava · illustratsioon** |
| [![Filmide ja seriaalide otsing plakatiruudustiku ning paketi-, liigi-, žanri- ja aastafiltritega](docs/screenshots/otsing.webp)](docs/screenshots/otsing.webp) | [![Telekava illustratsioon: kanalite saateruudustik ja valitud saate info looduskaadri taustal](docs/screenshots/telekava-illustratsioon.webp)](docs/screenshots/telekava-illustratsioon.webp) |
| Leia filmid ja seriaalid ühest vaatest. | Sirvi saatekava mängiva video peal. |

## Põhivõimalused

- viimati vaadatud kanal avaneb automaatselt;
- läbipaistev ja tihe EPG töötab mängiva video peal;
- telekava kuvab esmalt tänased saated ning laadib ülejäänud päevad taustal; laadimise olek on ekraanil nähtav;
- otse-TV ja Go3 pakutav järelvaatamine;
- eraldi filmide ja seriaalide kataloog, otsing, hooajad ja osad, Go3 profiiliga sünkroonitav vaatamisjärg ning kohalik nimekiri;
- Go3 enda järjestusega populaarseimate filmide rida ja „Vaata kõiki” vaade;
- kiire kanaliriba, lemmikud ning muudetavad kanalinumbrid;
- kanalivahetus `CH+/CH−`, D-padi ja numbriklahvidega;
- ajanihe, 10-sekundiline kerimine ja saatevahetuste markerid ajaribal;
- saate meeldetuletused ja automaatne kanalile lülitumine värvinuppudega;
- kanaliteülene heli- ja subtiitrikeele eelistus;
- Go3 vaatamisprofiilid ning turvaline QR-/seadmekoodiga sidumine;
- Android MediaSessioni tugi, et telefon ja süsteem näitaksid kanalit ning saadet;
- täisekraanil avatav ilmateade hetke-, tunni- ja nelja päeva prognoosiga;
- punase nupuga avatav „Täna õhtul” vaade lemmikkanalite saadete, meeldetuletuste ja automaatlülitustega;
- rohelise nupuga avatavad valitud peatuse järgmised ühistranspordi väljumised;
- serveripoolse vaatamisseansi korrektne sulgemine kanali vahetamisel, rakendusest väljumisel ja unerežiimis.

## Nõuded

- Android TV või Google TV, Android 9 või uuem;
- aktiivne Go3 tellimus;
- teleris lubatud tundmatutest allikatest paigaldamine;
- soovituslikult vähemalt 10 Mbps internetiühendus.

Samsung Tizeni ja LG webOS-i jaoks see APK ei sobi. Need platvormid vajavad eraldi rakendust.

## APK paigaldamine

### 1. Laadi APK alla

Ava GitHubi lehel [Releases](https://github.com/rihokirss/Go3-TV-Plus/releases/latest) ja laadi alla `Go3-Air-<versioon>.apk`.

### 2. Paigalda mälupulgalt

Järgmised sammud eeldavad, et teleris on juba rakendus, millega saab mälupulgal olevaid faile sirvida.

1. Kopeeri allalaaditud `Go3-Air-<versioon>.apk` arvutis mälupulga juurkausta, et seda oleks teleris lihtne leida.
2. Eemalda mälupulk arvutist turvaliselt ja ühenda see teleri USB-pessa.
3. Ava teleris failibrauser ning vali USB-mäluseade.
4. Leia kopeeritud APK ja vajuta puldil `OK`.
5. Kui Android paigaldamise blokeerib, vali kuvatud `Seaded` ning luba sellel failibrauseril tundmatuid rakendusi installida.
6. Mine failibrauserisse tagasi, ava APK uuesti ja vali `Installi`.
7. Pärast paigaldamist vali `Ava` või käivita **Go3 Air** teleri rakenduste nimekirjast.

FAT32-vormingus mälupulk töötab Android TV seadmetega üldjuhul kõige kindlamalt. Kui teler APK-d ei näita, vali failibrauseris kõigi failide kuvamine või proovi teist USB-pesa.

Google TV-s asub vastav luba tavaliselt menüüs:

```text
Seaded → Rakendused → Erijuurdepääs → Tundmatute rakenduste installimine
```

Menüü täpne nimi sõltub teleri tootjast ja Androidi versioonist. Pärast paigaldamist võib tundmatute rakenduste loa soovi korral uuesti välja lülitada.

### Alternatiiv: paigaldamine ADB-ga

Luba teleris arendaja valikud ja Wireless debugging, ühenda arvuti teleriga ning käivita:

```bash
adb connect TELERI_IP:ADB_PORT
adb install -r Go3-Air-0.5.7.apk
```

`-r` uuendab olemasolevat rakendust ja jätab sidumise ning seaded alles. Kui Android kuvab `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, on sama paketiga rakendus allkirjastatud teise võtmega. Vana rakenduse eemaldamine lahendab konflikti, kuid kustutab selle kohalikud seaded ja konto sidumise.

Tehniline paketitunnus on ajaloolise uuendusühilduvuse tõttu `ee.local.go3tvplus.debug`; avaldatud APK ise ei ole debuggable.

### 3. Seo Go3 konto

1. Ava teleris Go3 Air.
2. Skanni kuvatav QR-kood telefoniga või sisesta ekraanil olev seadmekood.
3. Kinnita seade oma Go3 kontol.
4. Kui kontol on mitu Go3 profiili, vali soovitud vaatamisprofiil.

Parooli rakendusse ei sisestata ega salvestata. Tokenid hoitakse Android Keystore'iga kaitstult.

## Puldinupud

| Nupp | Toiming |
|---|---|
| `CH+ / CH−` | Vaheta kanal kohe ja näita kanaliriba |
| `↑ / ↓` | Ava kanaliriba ja vali kanal |
| `→` | Ava EPG; EPG-s liigu järgmise saate juurde |
| `←` | Ava peamenüü; EPG-s liigu eelmise saate juurde |
| `OK` | Kinnita valik; mängijavaates ava ajariba |
| Ajaribal `↑` | Alusta vaadatavat saadet algusest, kui järelvaatamine on saadaval |
| Hoia EPG-s `OK` | Vaheta kõigi kanalite ja lemmikute filtrit |
| EPG-s `punane / roheline` | Eelmine / järgmine päev |
| EPG-s `kollane` | Lisa või eemalda saate meeldetuletus |
| EPG-s `sinine` | Lisa või eemalda automaatne kanalile lülitumine |
| Täisekraanil `sinine` | Lülita kell sisse või välja; valik jäetakse meelde |
| Täisekraanil `kollane` | Ava ilmateade; `kollane` või `BACK` sulgeb selle |
| Täisekraanil `punane` | Ava „Täna õhtul” saatekava; `punane` või `BACK` sulgeb selle |
| Täisekraanil `roheline` | Ava ühistranspordi väljumised; `roheline` või `BACK` sulgeb selle |
| `GUIDE / MENU` | Ava EPG, kui puldil vastav nupp leidub |
| `1–9`, seejärel `0–9` | Sisesta 1–3-kohaline kanalinumber; häälestus pärast sisestuspausi |
| `0` eraldi | Vaheta eelmisele kanalile; korduv vajutus lülitab kahe viimase kanali vahel |
| `BACK` | Sulge esmalt aktiivne kiht, seejärel rakendus |
| `HOME` | Peata taasesitus ja sulge Go3 serveriseanss |

Peamenüü avaneb vasaku noolega: **Televisioon, Filmid, Seriaalid, Otsing,
Minu nimekiri, Seaded**. Filmide ja seriaalide valik avaneb kohalikust vahemälust
ning värskeneb lehekaupa. TV jätkab sirvimise taga mängimist. Saatekava sisaldab
tavapäraseid saateid ja järelvaatamist; tulevase saate meeldetuletuse või
kanalile lülitumise saab lisada kollase ja sinise nupuga.

**Seaded → Ainult minu paketi kanalid** on vaikimisi sees. Vajuta OK, et näha kõiki
kanaleid. Lukuga kanali valimisel ilmub teade ja senine kanal mängib edasi.
Rakendus jätab valiku iga profiili jaoks meelde. Käivitamisel ja profiili vahetamisel
värskendab rakendus kanalite loendit ning kontrollib vaatamisõigusi. Õigusi kontrollitakse
ka telekava automaatsel värskendamisel. Kui õiguste kontroll ebaõnnestub, kasutab
rakendus kuni kuue tunni vanust tulemust. Ilma kehtiva tulemuseta on näha kõik kanalid.

Kataloogis kuvatakse vaikimisi konto paketti kuuluv sisu. **Kogu kataloog** näitab
ka lukustatud ja kontrollimata õigusega teoseid eraldi tähisega. Otsing toetab
pealkirja ja algpealkirja ning täpitähtedeta sisestust. Žanri-, aasta- ja liigifiltrid
ning sortimine on saadaval ka „Vaata kõiki” ruudustikus.

Žanrid laaditakse lehekaupa kogu kataloogi jaoks, teoseid eraldi avamata.
**Populaarseimad filmid Go3-s** kasutab Go3 enda nädala edetabeli järjestust,
säilitab paketifiltri ning avaneb ka „Vaata kõiki” ruudustikuna. Kui teenus
edetabelit ei paku, peidetakse rida; võrguvea korral säilib varem laaditud valik.

**Jätka vaatamist** sünkroonib edenemise valitud Go3 profiiliga mõlemas suunas.
Võrguühenduseta muudatused säilivad teleris ja saadetakse ühenduse taastumisel.
**Minu nimekiri** jääb selle teleri profiilipõhiseks nimekirjaks.
Edenemine salvestatakse iga 10 sekundi järel ning pausil,
kerimisel ja väljumisel. Vähemalt 95% läbimisel loetakse teos vaadatuks.
Seriaali järgmise osa 10-sekundilise loenduse tühistab BACK; OK alustab kohe.
Automaatse jätkamise saab välja lülitada menüüs **Seaded → Vaatamise eelistused**.
Ostmist, laenutamist ega Go3 konto nimekirja muutmist ei lisata.

Filmist või episoodist BACK taastab detailvaate ja TV-tausta. Kataloogi sirvimisel
läheb BACK eelmisele vaatele; otsinguklaviatuuri sulgemine jätab kataloogi avatuks.
Numbrid ja kanalivahetusnupud kataloogi taga TV kanalit ei vaheta.

Ilmateate vaikimisi asukoht on Suurupi. Seda saab muuta menüüst
`Seaded → Asukohad → Ilmateate asukoht`; asukoha otsing ja prognoos kasutavad Open-Meteo teenust.

Menüüs **Heli ja subtiitrid** vali üles- ja allanoolega rida ning muuda
vasaku ja parema noolega keelt, kirja suurust, värvi, tausta või kõrgust.
Näidistekst muutub kohe. Valikud salvestatakse automaatselt ja kehtivad
kõigil kanalitel ning järelvaatamisel. Subtiitrite keele valik „Väljas”
lülitab subtiitrid välja.

Vaikimisi on tekstipõhised subtiitrid valged, musta piirjoonega ja taustata.
Suurus 100% järgib teleri subtiitrite seadet. Tekst paikneb all keskel,
alumisest servast vaikimisi 7,5% kõrgusel. Üles paigutatud teksti asukoht,
kursiiv, rasvane kiri ja allajoonimine säilivad.

**Asukohad** koondab ilma asukoha, bussipeatuse ja mereilma punktid. Mereilmas
saab valida kaks Ilmateenistuse mõõtejaama. Prognoosipunkti saab vasaku/parema
noolega määrata nende vahele või ühe jaama juurde. Mõõtmised tulevad valitud
jaamadest; tuule ja nähtavuse prognoos valitud koordinaatidelt ning laineprognoos
lähimast merevõrgu punktist. Jaamade saadaolevad näitajad võivad erineda.
Asukohad salvestatakse eraldi igasse telerisse. BACK viib alati ühe taseme tagasi,
jättes fookuse samale seadereale.

## TCL-i Prime Video ja Sony Netflixi nupp

Repos on eraldi valikuline, teleri tootja ära tundev `tclredirect` helper. See
suunab testitud TCL Google TV Prime Video nupu või Sony BRAVIA Netflixi nupu
Go3 Airi rakendusse ning töötab ka pärast teleri täielikku restarti. TCL-i
lahendus eeldab, et võrgu-ADB jääb teleris lubatuks; Sony lahendus kasutab
püsivat ligipääsetavuse võtmefiltrit ega vaja pärast seadistamist võrgu-ADB-d.
Helper ei kuulu põhi-APK-sse, sest lahendus sõltub konkreetsest telerist ja
puldist.

Paigaldamine, taastamine, turvapiirangud ja tehniline taust on kirjas
[nupusuunaja märkmetes](docs/tcl-prime-button-redirect.md).

## Uuendamine

Laadi uuem APK Releases-lehelt ja paigalda see vana peale. Rakendus asendatakse ning konto sidumine, lemmikud, kanalinumbrid ja muud eelistused jäävad alles, kui paketitunnus ja allkiri ühtivad.

Rakendus kontrollib käivitamisel kuni kord ööpäevas GitHubi uusimat stabiilset
väljalaset. Uue versiooni teates saab valida
**Uuenda** või **Hiljem**. Käsitsi saab kontrollida menüüst
**Seaded → Rakenduse uuendused**. Kontrolli ebaõnnestumine ei sega vaatamist.

Uuendaja laadib APK alla ning kontrollib selle kontrollsummat, paketitunnust,
versiooni ja allkirja. Esimesel korral tuleb Androidi seadetes lubada Go3 Airil
tundmatute rakenduste paigaldamine. Android küsib paigaldusele kinnitust;
paigaldamise ajaks peatub taasesitus. Konto sidumine ja seaded jäävad alles.

Kui rakenduses uuendamise võimalus puudub, paigalda uus APK üks kord käsitsi.
Edaspidi saab uuendada rakenduse seest. Play Store'i versiooni pole.

Versioonide muudatuste logi on [GitHubi reliiside juures](https://github.com/rihokirss/Go3-TV-Plus/releases).

## Teadaolevad piirangud

- Go3 API ei ole avalik ning teenuse muudatus võib ajutiselt sidumise, EPG või taasesituse katki teha.
- Kanalite ja saadete taasesitus eeldab Go3 vaatamisõigust.
- Go3 seadme- ja samaaegsete striimide piirangud kehtivad ka selles rakenduses.
- Widevine'i, geoblokki, paketipiiranguid ega muid teenuse kaitseid ei murta.
- Mõne saate järelvaatamine sõltub Go3 õigustest ja sellest, kas teenus annab toimiva catch-up kirje.

## Lähtekoodist ehitamine

Vaja on JDK 17 või uuemat ning Android SDK platvorme 37.1 (rakendus) ja 37.0 (nupusuunaja).

```bash
./gradlew testDebugUnitTest packageSideloadApk
```

Minifitseeritud sideload-APK tekib asukohta:

```text
dist/Go3-Air-<versioon>.apk
```

Avaldatud versiooni allkirjavõtit repos ei hoita. Teise võtmega ehitatud APK ei saa GitHub Release'ist paigaldatud rakendust kohapeal uuendada.

## Arhitektuur ja turvalisus

- `domain/Go3Gateway.kt` — teenusespetsiifiline liides UI ja andmekihi vahel;
- `data/AuthCoordinator.kt` — QR-kood, pollimine, aegumine ja tokeni uuendamine;
- `data/local/` — Roomi vahemälu, DataStore'i eelistused ja Android Keystore'iga kaitstud tokenid;
- `player/TvPlayer.kt` — Media3 ExoPlayer, MediaSession ja ametlik DRM-voog;
- `ui/TvViewModel.kt` — EPG, kanalite, puldi ja taasesituse olek;
- `ui/Go3TvApp.kt` — Android TV kasutajaliides;
- `catalog/` — eraldi kataloogi olek, Room/FTS, profiilipõhine vaatamisjärg ja Coil-pildid; [andmelepingud](docs/catalog-contracts.md).

Rakendus ei logi HTTP kehi, bearer-token'e ega DRM-päiseid. HAR-id, võtmed, APK-d ja lokaalsed captures-failid on Gitist välistatud. Täpsem info: [turvalisus](docs/SECURITY.md).

## Vastutuse piirang

Projekt on eksperimentaalne ja mõeldud isiklikuks kasutuseks. Kasutaja vastutab selle eest, et rakenduse kasutamine vastaks tema Go3 lepingu tingimustele ja kohalikele õigusaktidele.
