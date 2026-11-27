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
relevé 14,4 = CSV 14,4 = email 14,4/20.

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

## Bilan

Fichiers modifiés (4, aucun créé, aucune classe déplacée) :
- `src/main/java/hei/school/Exercise.java` : ajout de `gradeOn20(...)`.
- `src/main/java/hei/school/SubmissionController.java` : règle dans le détail et la notation.
- `src/main/java/hei/school/GradeReport.java` : règle dans le relevé.
- `src/main/java/hei/school/CsvExport.java` : règle dans l'export CSV.

Résultat : une seule formule, un seul arrondi, valeurs identiques partout.
Limite assumée : aucun test automatique n'a été ajouté (le module ne le demande pas) ;
la règle reste vérifiée manuellement sur les données de démonstration.
