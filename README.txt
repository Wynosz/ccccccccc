Customizer crosshair and attack indicator - by Wynos_
To jest KOD ZRODLOWY (nie ma tu gotowych .jar) i nie byl jeszcze kompilowany ani testowany w grze.

JAK ZBUDOWAC
A) GitHub (bez instalowania): utworz repozytorium, wrzuc CALA zawartosc folderu
   (razem z ukrytym .github), zakladka Actions -> build -> pobierz jary z "Artifacts".
B) Na PC: Java 21 + Gradle 9.2.1, potem build_all.bat
   (jedna wersja: gradle build -Pmc=1.21.11). Jary: build/<wersja>/libs/
Do gry potrzebne sa Fabric Loader i Fabric API.

STEROWANIE
Right Shift - menu (mozna zmienic: Controls -> Customizer (Cross & Attack))
Plansza: LPM rysuje, PPM kasuje, scroll przybliza, srodkowy przycisk przesuwa.
Kolory pod plansza: LPM = kolor, PPM = kolor na targecie. Hex mozna wpisac recznie.
Wskaznik ataku widac podczas ladowania, a pelny tylko gdy celujesz w moba/gracza.
