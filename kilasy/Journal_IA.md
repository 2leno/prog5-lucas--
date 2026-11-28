# Journal IA — Kilasy

Outil utilisé : opencode (modèle deepseek-v4.1-flash-free), en terminal, sur le dépôt `hei-kilasy` v1.3.0.

## Changement C1 : pénalité de retard

Règle demandée par le client : −10 % de la note par jour de retard entamé,
plafond −50 %, note jamais négative, et note identique dans la correction,
le relevé de notes et l'export CSV.

### Échange 1 — implémentation de la règle
Demande : « Applique une pénalité de retard de −10 % par jour entamé
(plafond −50 %) sans réorganiser le code. La note doit être la même dans
la correction, le relevé et l'export CSV. »

Proposition : ajouter une seule méthode statique `Exercise.gradeOn20(rawPoints,
maxPoints, deadline, submittedAt)` dans le fichier `Exercise.java` existant,
puis l'appeler aux 4 endroits qui recalculaient la note (détail d'une soumission,
notation, relevé, export CSV). Pas de nouvelle classe, pas de déplacement.

Décision : gardé.
Pourquoi : le module impose des modifications minimales et interdit la
réorganisation ; centraliser dans un fichier existant supprime la duplication
sans changer l'architecture. La règle et l'arrondi ne vivent plus qu'à un seul endroit.

Vérification : `mvn -DskipTests compile` → BUILD SUCCESS.

### Échange 2 — cohérence des arrondis
Demande : « Vérifie que la correction, le relevé et le CSV donnent exactement
la même valeur, y compris après arrondi. »

Proposition : l'ancien export CSV utilisait `Math.floor`, alors que le détail
et la notation utilisaient `Math.round`. Aligner le CSV sur le même arrondi
(`Math.round(x * 10) / 10.0`) via `gradeOn20`, et formater le CSV en `%.1f`.

Décision : gardé.
Pourquoi : sans cet alignement, une même soumission pouvait afficher 13,9 en
correction et 13,8 dans le CSV. C'était exactement le défaut de la version naïve.

Vérification (soumission 8/10, 1 jour de retard) : correction 14,4 =
relevé 14,4 = CSV 14,4 = email 14.4/20.

### Échange 3 — cas limites
Demande : « Vérifie le jour même, le plafond et la note négative. »

Proposition : `ChronoUnit.DAYS.between(deadline, submittedAt.toLocalDate())`
donne 0 le jour de l'échéance (pas de pénalité) ; `Math.min(lateDays * 0.10, 0.50)`
plafonne à −50 % ; une borne à 0 empêche toute note négative.

Décision : gardé.
Pourquoi : couvre les exemples du client sans code superflu.

Vérification (note brute 16/20, « Tri à bulles ») : à l'heure 16,0 ;
1 jour 14,4 ; 3 jours 11,2 ; 8 jours 8,0 (plafond) ; échéance le jour même non pénalisée.

### Échange 4 — environnement
Demande : « L'application ne se connecte pas à la bonne base. »

Proposition : un service PostgreSQL local Windows (`postgresql-x64-17`) occupait
le port 5432 et prenait la place du conteneur Docker. Vérification faite sur un
port temporaire 5433, sans modifier la configuration du projet.

Décision : gardé comme diagnostic.
Pourquoi : le problème vient de l'environnement, pas du code C1.

## Changement C2 : notification par SMS

Demande du client : prévenir l'étudiant par SMS en plus de l'email quand sa note est
publiée. Le fournisseur n'est pas choisi : le SMS est simulé dans les logs.

### Échange 1 — version naïve
Demande : « Ajoute un SMS à côté de l'email, sans réorganiser le code. »

Proposition : 4 lignes dans `SubmissionController.grade(...)`, juste après l'email,
un `System.out.println("[SMS] ...")` qui réutilise la note déjà calculée.

Décision : refusé.
Pourquoi : cette version viole deux critères du client. Le fournisseur est codé en dur
dans la notation, donc changer de fournisseur obligerait à modifier `grade()`. Et une
exception du SMS remonterait en HTTP 500 alors que la note est déjà enregistrée.

### Échange 2 — port et adaptateurs
Demande : « Fais en sorte que changer de fournisseur ne touche pas à la notation. »

Proposition : un port `GradeNotifier` (application) avec un événement `GradePublished`
(nom, email, téléphone, titre, note, feedback). Deux adaptateurs (infrastructure) :
`EmailGradeNotifier` (email inchangé, critique) et `SmsLogGradeNotifier` (SMS simulé
dans les logs, non critique). `SubmissionController.grade(...)` dépend de
`GradeNotifications`, jamais d'un fournisseur.

Décision : gardé.
Pourquoi : la notation ne connaît que le port. Demain, WhatsApp = un adaptateur
`WhatsAppGradeNotifier` de plus, zéro modification dans `grade()`.

### Échange 3 — panne du SMS
Demande : « Si l'envoi du SMS échoue, que devient la note ? »

Proposition : la note est enregistrée avant `publish()`. `GradeNotifications` entoure
chaque notifier d'un `try/catch` : si le notifier est critique (email), l'exception
remonte comme avant ; sinon (SMS), elle est loggée en `warn` et les autres notifiers
continuent. Un test (`GradeNotificationsTest`) simule un notifier en panne.

Décision : gardé.
Pourquoi : critère 2 respecté : le SMS ne peut ni annuler ni masquer une note déjà publiée.

Vérification : `mvn test` → 2 tests verts (panne SMS non bloquante ; panne email propagée).
Test réel (note 8/20) : l'email part, puis le log affiche
`[SMS] +261 34 00 000 01 : Votre note pour « Tri à bulles » est disponible : 8,0/20.`
Panne réelle (exception dans `SmsLogGradeNotifier`) : la requête répond 200, la note 9,0
reste en base, et le log affiche
`WARN ... Notification SmsLogGradeNotifier failed ...: SMS provider outage`.

## Changement C3 : exercices minutés

Demande du client : en plus (ou à la place) de l'échéance, un exercice peut avoir
une durée en minutes. L'étudiant démarre le chrono, et une soumission après la
durée est refusée (HTTP 422). Les exercices sans durée ne changent pas, la
pénalité de retard de C1 reste valable par rapport à l'échéance, et le relevé
indique le temps utilisé.

### Échange 1 — où mettre les règles de temps
Demande : « Une durée, un départ, une fin : sans réorganiser le code. »

Proposition : une classe de domaine `SubmissionWindow` (record : échéance
nullable, durée nullable) qui porte `daysLate`, `isLate`, `isTimeOver` et
`endsAt`. `Exercise.gradeOn20(...)` prend désormais cette fenêtre au lieu de
l'échéance seule, et `Exercise.windowOf(row)` la construit depuis une ligne SQL.

Décision : gardé.
Pourquoi : la pénalité C1 lit `daysLate` dans le même objet, donc une seule règle
de temps et aucun calcul dupliqué ; pas de nouveau repository, pas de classe
déplacée.

### Échange 2 — mémoriser le départ
Demande : « Le chrono doit-il repartir à zéro si l'étudiant relance ? »

Proposition : table `exercise_start (exercise_id, student_id, started_at)` avec
clé primaire composite. `POST /exercises/{id}/start` insère au premier appel
(201) et renvoie le départ existant aux suivants (200), donc relancer ne remet
pas le chrono à zéro.

Décision : gardé.
Pourquoi : un étudiant ne peut pas s'offrir une durée neuve en rappelant l'endpoint.

### Échange 3 — refus après la durée
Demande : « Que se passe-t-il si la soumission arrive trop tard ? »

Proposition : dans `SubmissionController.submit`, si l'exercice est minuté :
sans départ → 422 avec un message qui indique l'endpoint à appeler ; après
`startedAt + durée` → 422 avec la durée et l'heure de départ. Aucune ligne n'est
insérée dans `submission`.

Décision : gardé.
Pourquoi : critère explicite du client, et la soumission refusée ne laisse pas de trace.

### Échange 4 — compatibilité avec C1 et C2
Demande : « Les exercices sans durée et la pénalité existante ne doivent pas changer. »

Proposition : `duration_minutes` et `deadline` sont nullables ; sans durée,
`isTimed()` est faux et `submit` ne fait aucun contrôle 422. La note reste
calculée par `Exercise.gradeOn20(...)` avec `SubmissionWindow.daysLate`, donc
−10 %/jour plafonné à −50 %. Le relevé ajoute `durationMinutes` et
`timeUsedMinutes` (départ → soumission) ; le CSV laisse l'échéance vide et
calcule « en retard » via la fenêtre.

Décision : gardé.
Pourquoi : C1 et C2 restent identiques pour les exercices existants ; seuls les
exercices minutés gagnent le nouveau comportement.

Vérification : `mvn test` → 7 tests verts (5 `SubmissionWindowTest`, 2
`GradeNotificationsTest`).
Scénarios réels : sans départ 422 ; départ puis soumission dans la minute 201 ;
soumission 65 s après un exercice d'1 minute 422 ; exercice sans durée 201 sans
départ ; exercice minuté avec échéance dépassée de 3 jours → note 16/20 devient
11,2 (pénalité C1 conservée) ; relevé avec `durationMinutes` et
`timeUsedMinutes` ; CSV avec échéance vide pour un exercice sans échéance.

## Bilan

C1 — fichiers modifiés (4, aucun créé, aucune classe déplacée) :
- `src/main/java/hei/school/Exercise.java` : ajout de `gradeOn20(...)`.
- `src/main/java/hei/school/SubmissionController.java` : règle dans le détail et la notation.
- `src/main/java/hei/school/GradeReport.java` : règle dans le relevé.
- `src/main/java/hei/school/CsvExport.java` : règle dans l'export CSV.

C2 — fichiers créés (5) :
- `src/main/java/hei/school/application/GradePublished.java` : événement « note publiée ».
- `src/main/java/hei/school/application/GradeNotifier.java` : port de notification.
- `src/main/java/hei/school/application/GradeNotifications.java` : envoi à tous les notifiers, panne non critique ignorée.
- `src/main/java/hei/school/infrastructure/EmailGradeNotifier.java` : email inchangé, critique.
- `src/main/java/hei/school/infrastructure/SmsLogGradeNotifier.java` : SMS simulé dans les logs, non critique.

C2 — fichiers modifiés (2) :
- `src/main/java/hei/school/SubmissionController.java` : la notation délègue à `GradeNotifications`.
- `pom.xml` : dépendance de test `spring-boot-starter-test`.

C2 — test ajouté (1) :
- `src/test/java/hei/school/application/GradeNotificationsTest.java` : panne SMS non bloquante, panne email propagée.

C3 — fichiers créés (2) :
- `src/main/java/hei/school/domain/SubmissionWindow.java` : fenêtre d'un exercice (échéance et/ou durée), règles de retard et de temps.
- `src/test/java/hei/school/domain/SubmissionWindowTest.java` : 5 tests (sans échéance, durée dépassée, sans durée, pénalité C1, validation).

C3 — fichiers modifiés (7) :
- `src/main/java/hei/school/Exercise.java` : `durationMinutes`, `windowOf(row)`, `gradeOn20(..., SubmissionWindow, ...)`.
- `src/main/java/hei/school/ExerciseController.java` : échéance nullable, création avec durée, `POST /exercises/{id}/start`.
- `src/main/java/hei/school/SubmissionController.java` : contrôles 422 (départ manquant, durée dépassée).
- `src/main/java/hei/school/GradeReport.java` : `durationMinutes`, `timeUsedMinutes`, échéance nullable.
- `src/main/java/hei/school/CsvExport.java` : échéance nullable et « en retard » via la fenêtre.
- `src/main/resources/schema.sql` : `deadline` nullable, `duration_minutes`, table `exercise_start`.
- `README.md` : endpoint de départ et règles des exercices minutés.

Résultat : une seule formule, un seul arrondi, valeurs identiques partout ; le SMS
affiche la même note que l'email et le relevé ; une panne SMS ne remet pas en cause
la publication de la note. Les exercices minutés refusent une soumission hors durée
sans rien enregistrer, et les exercices sans durée gardent le comportement C1.
Limite assumée : l'email reste critique (comportement inchangé) ; le SMS est simulé
dans les logs tant que le fournisseur n'est pas choisi.
