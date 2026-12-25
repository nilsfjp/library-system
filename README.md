# Bibliotekssystem

Ett konsolbaserat bibliotekssystem utvecklat i Java som grupparbete i kursen **Objektorienterad analys och design** vid
**Teknikhögskolan**.

Projektet är byggt för att träna på objektorientering, trelagersarkitektur, JDBC och databasintegration mot MySQL. Fokus
har varit att skapa en tydligt strukturerad Java-applikation där låntagare och bibliotekarier har olika flöden och
behörigheter.

## Grupp

- Nils Paulsson (`nilsfjp`)
- Dhannea Pearl Pettersson (`dhannea-pearl`)
- Olena Vitkovska (`olenavitkovska86-ops`)

## Projektöversikt

Systemet hanterar ett bibliotek med böcker, författare, kategorier, medlemmar och lån. Applikationen är textbaserad och
används via menyer i terminalen. Den är uppdelad i separata lager för presentation, affärslogik och dataåtkomst, vilket
gör den enkel att följa och vidareutveckla.

## Funktioner

### Låntagare

- Visa alla böcker
- Söka efter böcker på titel, författare eller kategori
- Låna en bok
- Se aktiva lån
- Förlänga ett aktivt lån en gång, om det inte är försenat
- Lämna tillbaka ett lån
- Se lånehistorik
- Visa och uppdatera egen profil
- Byta eget lösenord

### Bibliotekarie

- Se alla aktiva lån i systemet
- Registrera återlämning av lån
- Visa alla böcker
- Söka efter böcker
- Lägga till nya böcker
- Justera antalet exemplar för en bok
- Mjukradera en bok som inte är utlånad
- Visa alla låntagare
- Söka fram en låntagare
- Skapa nya låntagarkonton
- Uppdatera låntagare
- Ta bort låntagare utan aktiva lån
- Byta lösenord åt låntagare
- Visa, söka, skapa och uppdatera författare

## Roller och regler

Systemet arbetar med rollerna `READER` och `LIBRARIAN`.

Medlemsstatus påverkar vad som är tillåtet:

- `active` ger vanlig åtkomst enligt roll
- `suspended` tillåter inloggning men blockerar nya lån och förlängning
- `expired` blockerar inloggning

Lån skapas med en standardlånetid på två veckor och kan förlängas en gång så länge lånet inte redan är försenat.

## Teknisk lösning

- Java 21 och Maven
- JDBC mot MySQL (`mysql-connector-j`)
- Trelagersarkitektur med rollkontroll i servicelagret
- DTO:er och mapper-klasser mellan lager
- Streams, lambda-uttryck och `Optional`
- `record` för vissa DTO:er i lånehanteringen
- SQL-transaktion vid skapande av bok med kopplad författare och kategori
- Saltad PBKDF2-hashning för lösenord med automatisk uppgradering av äldre seed-lösenord vid inloggning
- Automatiserade enhets- och integrationstester med JUnit 5, Mockito och H2

## Projektstruktur

- `pom.xml` - Maven-konfiguration och beroenden
- `src/main/java/Main.java` - startklass för applikationen
- `src/main/java/ui/` - menyer, konsolutskrifter och autentisering
- `src/main/java/book/` - bokhantering
- `src/main/java/loan/` - lånehantering
- `src/main/java/member/` - medlemmar, profiler, lösenordshashning och adminflöden
- `src/main/java/author/` - författarhantering
- `src/main/java/category/` - kategorier
- `src/main/java/base/` - gemensamma basklasser för controller, service och repository
- `src/main/resources/` - exempelkonfiguration för databasen (`example-database.properties`)
- `src/test/java/` - automatiserade tester som körs utan aktiv MySQL-server
- `db/` - SQL-skript för schema och seed-data (`generate-library.sql`)
- `docs/` - kravspecifikation, menyskiss och ERD

## Databas

Projektet använder en lokal MySQL-databas. SQL-skriptet i `db/generate-library.sql` skapar schema och seed-data för
bland annat:

- 200 böcker
- 60 författare
- 12 kategorier
- 50 medlemmar
- ett antal aktiva och avslutade lån

Databasen läses in via en lokal `src/main/resources/database.properties`-fil (som är ignorerad av Git).

Om du uppgraderar en befintlig databas som skapades med en äldre version av skriptet (där `members.password` var
`VARCHAR(50)`), bredda kolumnen innan du loggar in så att PBKDF2-hashar får plats:

```sql
ALTER TABLE members MODIFY password VARCHAR(255) NOT NULL DEFAULT 'password';
```

## Kom igång

### Förutsättningar

- JDK 21 eller senare
- Maven 3.9+
- En lokal MySQL-server (för att köra applikationen)
- En IDE, till exempel IntelliJ IDEA

### Starta projektet

1. Skapa databasen genom att köra `db/generate-library.sql` i MySQL.
2. Kopiera `src/main/resources/example-database.properties` till `src/main/resources/database.properties` och lägg in era
   lokala uppgifter.
3. Bygg och kör testsviten med `mvn test` (kräver ingen aktiv MySQL-server).
4. Starta applikationen via `Main` i er IDE, eller från terminalen med `bash ./test.sh`.

Exempel på `src/main/resources/database.properties`:

```properties
DB_URL=jdbc:mysql://localhost:3306/library
DB_USERNAME=root
DB_PASSWORD=your_password
```

Skriptet `test.sh` kompilerar projektet med Maven, bygger runtime-classpath och startar sedan `Main`.

## Demokonton

| Roll          | Status    | E-post                      | Lösenord   |
|---------------|-----------|-----------------------------|------------|
| Bibliotekarie | Active    | `emma.hill88@email.com`     | `QaMzTpLs` |
| Låntagare     | Active    | `abigail.thomas4@email.com` | `PlMnBcXa` |
| Låntagare     | Suspended | `amelia.wright8@email.com`  | `CrFvTgBy` |
| Låntagare     | Expired   | `ava.white25@email.com`     | `NyUiOpAs` |

Kontot med status `expired` är framför allt användbart för att demonstrera systemets åtkomstregler, eftersom det inte
kan logga in. Vid första inloggningen med ett seed-konto uppgraderas lösenordet automatiskt från klartext till en saltad
PBKDF2-hash i databasen.

## Dokumentation i repot

- `docs/kravspec.md`
- `docs/menyskiss`
- `docs/Bibliotek_ERD.png`

## Avgränsningar

- Projektet är en konsolapplikation och har inget webbgränssnitt.
- Adminfunktionen "Remove Book Copy" justerar antal exemplar för en bok, inte bokmetadata.
- Kategorier används när böcker skapas men har ingen egen färdig meny för administration.
- Författare kan visas, sökas, skapas och uppdateras. Borttagning finns förberedd i koden men är inte aktiverad i
  bibliotekariemenyn.
- Tabeller för till exempel böter, notifikationer och recensioner finns i datamodellen och seed-datan, men ingår inte i
  den nuvarande konsolappen.

## Om projektet

Det här projektet har varit ett praktiskt sätt att omsätta kursens innehåll i kod: objektorienterad design, separation
of concerns, databaskoppling via JDBC och tydlig struktur mellan lager. Målet har inte varit att bygga ett fullständigt
bibliotekssystem, utan ett genomarbetat skolprojekt som visar hur de centrala delarna i kursen kan användas i en
verklighetsnära applikation.
