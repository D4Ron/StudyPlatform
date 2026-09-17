# -*- coding: utf-8 -*-
"""Informatique."""
from common import course, chapter, p, h, ul, quote, code, link

COURSES = [

    course(
        'bases-de-la-programmation',
        'Bases de la programmation',
        "Variables, conditions et boucles : les trois constructions qui suffisent à "
        "écrire presque n'importe quel programme.",
        'Informatique', 'UNIVERSITY',

        chapter('intro', "Ce qu'un programme est",
            p("Un programme est une suite d'instructions exécutées dans l'ordre par une machine "
              "qui ne devine rien. Toute la difficulté de l'apprentissage vient de là : "
              "l'ordinateur fait exactement ce qu'on a écrit, pas ce qu'on voulait écrire."),
            p("Trois constructions suffisent à exprimer n'importe quel algorithme : la "
              "**séquence** (faire ceci puis cela), la **condition** (faire ceci ou cela selon "
              "le cas) et la **répétition** (refaire tant que). Ce résultat porte le nom de "
              "théorème de Böhm-Jacopini, et il explique pourquoi tous les langages se "
              "ressemblent malgré leurs syntaxes différentes."),
        ),

        chapter('variables', 'Variables et types',
            p("Une variable est un nom donné à un emplacement de mémoire. On y range une valeur, "
              "on la relit, on la remplace."),
            code("age = 20\n"
                 "nom = \"Kossi\"\n"
                 "moyenne = 14.5\n"
                 "inscrit = True"),
            ul("Un **entier** (`int`) compte : 0, 42, -7",
               "Un **flottant** (`float`) mesure : 14.5, 3.14",
               "Une **chaîne** (`str`) contient du texte, entre guillemets",
               "Un **booléen** (`bool`) ne vaut que `True` ou `False`"),
            p("Le signe `=` en programmation n'est **pas** l'égalité mathématique : c'est une "
              "affectation, une flèche vers la gauche. `x = x + 1` n'a aucun sens en algèbre "
              "et se lit très bien en programmation : « prends la valeur de x, ajoute 1, "
              "range le résultat dans x »."),
        ),

        chapter('conditions', 'Conditions',
            p("Une condition fait bifurquer l'exécution. Le programme évalue une expression "
              "booléenne et choisit une branche."),
            code("if moyenne >= 10:\n"
                 "    print(\"Admis\")\n"
                 "elif moyenne >= 8:\n"
                 "    print(\"Rattrapage\")\n"
                 "else:\n"
                 "    print(\"Ajourné\")"),
            p("L'ordre compte. Si le test `>= 8` venait en premier, un étudiant à 15 de moyenne "
              "serait envoyé au rattrapage : la première condition vraie l'emporte et les "
              "suivantes ne sont jamais évaluées. Placez toujours les cas les plus restrictifs "
              "en premier."),
            ul("`==` compare, `=` affecte — une confusion qui produit des bugs silencieux",
               "`and` exige les deux conditions, `or` en suffit d'une",
               "`not` inverse un booléen"),
        ),

        chapter('boucles', 'Boucles',
            p("Une boucle répète un bloc. On en distingue deux formes, selon qu'on connaît ou "
              "non le nombre de répétitions à l'avance."),
            code("# On sait combien de fois : boucle for\n"
                 "for i in range(5):\n"
                 "    print(i)          # 0 1 2 3 4\n\n"
                 "# On ne sait pas : boucle while\n"
                 "total = 0\n"
                 "while total < 100:\n"
                 "    total = total + 7"),
            p("Le danger de la boucle `while` est la boucle infinie : si la condition ne devient "
              "jamais fausse, le programme tourne indéfiniment. Vérifiez à l'écriture que "
              "**quelque chose dans le corps de la boucle rapproche de la sortie**."),
        ),

        chapter('fonctions', 'Fonctions',
            p("Une fonction nomme un bloc d'instructions pour le réutiliser. C'est le premier "
              "outil contre la duplication, et la duplication est la première cause de bugs : "
              "corriger un calcul copié à cinq endroits, c'est en oublier un."),
            code("def moyenne(notes):\n"
                 "    if len(notes) == 0:\n"
                 "        return 0\n"
                 "    return sum(notes) / len(notes)\n\n"
                 "print(moyenne([12, 15, 8]))   # 11.666...")
            ,
            p("Remarquez le test sur la liste vide. Sans lui, la fonction plante par division "
              "par zéro le jour où on l'appelle sur un étudiant sans note. **Penser aux cas "
              "limites fait partie de l'écriture d'une fonction**, pas d'une phase ultérieure."),
        ),
    ),

    course(
        'algorithmique-et-structures',
        'Algorithmique et structures de données',
        "Choisir la bonne structure et savoir estimer le coût d'un algorithme avant de "
        "l'écrire — la différence entre un programme qui passe à l'échelle et un qui s'effondre.",
        'Informatique', 'UNIVERSITY',

        chapter('complexite', 'Le coût des algorithmes',
            p("Deux programmes qui donnent le même résultat peuvent différer par un facteur "
              "mille sur un gros volume de données. La notation **grand O** décrit comment le "
              "temps d'exécution croît avec la taille de l'entrée, en ignorant les constantes."),
            ul("`O(1)` — constant : accéder à un élément d'un tableau par son indice",
               "`O(log n)` — logarithmique : la recherche dichotomique",
               "`O(n)` — linéaire : parcourir une liste une fois",
               "`O(n log n)` — le coût des bons tris",
               "`O(n²)` — quadratique : deux boucles imbriquées sur les mêmes données"),
            p("Pourquoi ignorer les constantes ? Parce qu'à grande échelle elles cessent de "
              "compter. Un `O(n²)` deux fois plus rapide reste battu par un `O(n log n)` dès "
              "que n devient grand — et n devient toujours grand."),
        ),

        chapter('recherche', 'Recherche et tri',
            p("Chercher un nom dans une liste non triée impose de la parcourir entièrement dans "
              "le pire cas : `O(n)`. Si la liste est **triée**, la recherche dichotomique coupe "
              "l'intervalle en deux à chaque étape et descend à `O(log n)`."),
            code("def recherche_dicho(liste, cible):\n"
                 "    bas, haut = 0, len(liste) - 1\n"
                 "    while bas <= haut:\n"
                 "        milieu = (bas + haut) // 2\n"
                 "        if liste[milieu] == cible:\n"
                 "            return milieu\n"
                 "        if liste[milieu] < cible:\n"
                 "            bas = milieu + 1\n"
                 "        else:\n"
                 "            haut = milieu - 1\n"
                 "    return -1"),
            p("Sur un annuaire d'un million d'entrées, la recherche linéaire fait jusqu'à un "
              "million de comparaisons, la dichotomique **vingt**. C'est le meilleur argument "
              "possible en faveur du tri : on trie une fois pour chercher vite ensuite."),
        ),

        chapter('structures', 'Structures de données',
            p("Le choix de la structure décide de ce qui sera rapide et de ce qui sera lent. "
              "Il n'existe pas de structure universellement meilleure, seulement des structures "
              "adaptées à un usage."),
            ul("**Tableau / liste** : accès instantané par indice, insertion au milieu coûteuse",
               "**Pile** (LIFO) : dernier entré, premier sorti — l'historique d'un navigateur",
               "**File** (FIFO) : premier entré, premier sorti — une file d'attente",
               "**Dictionnaire / table de hachage** : accès par clé en `O(1)` en moyenne",
               "**Arbre** : hiérarchie, recherche en `O(log n)` s'il est équilibré",
               "**Graphe** : des entités et leurs relations — un réseau de routes, des amitiés"),
            p("Exemple concret. Pour vérifier si un étudiant est inscrit, une liste impose un "
              "parcours ; un dictionnaire répond immédiatement. Le même programme peut passer "
              "de plusieurs secondes à quelques millisecondes par ce seul changement."),
        ),

        chapter('recursivite', 'Récursivité',
            p("Une fonction récursive s'appelle elle-même sur un problème plus petit. Elle exige "
              "deux choses, et l'oubli de la première est la cause de la quasi-totalité des "
              "plantages : un **cas de base** qui arrête la descente, et un appel qui "
              "**réduit** effectivement le problème."),
            code("def factorielle(n):\n"
                 "    if n <= 1:        # cas de base\n"
                 "        return 1\n"
                 "    return n * factorielle(n - 1)"),
            p("La récursivité exprime naturellement ce qui est défini de façon récursive : "
              "parcourir un arbre, explorer des dossiers imbriqués, résoudre les tours de Hanoï. "
              "Pour un simple compteur, une boucle reste plus claire et plus économe en mémoire."),
        ),
    ),

    course(
        'bases-de-donnees-sql',
        'Bases de données et SQL',
        "Modéliser des données sans les dupliquer, puis les interroger en SQL — "
        "le langage qui n'a pas bougé depuis quarante ans parce qu'il marche.",
        'Informatique', 'UNIVERSITY',

        chapter('modele', 'Le modèle relationnel',
            p("Une base relationnelle range les données en **tables** : des lignes (les "
              "enregistrements) et des colonnes (les attributs). Chaque table décrit un seul "
              "type de chose — les étudiants dans l'une, les cours dans l'autre."),
            p("Deux règles tiennent l'ensemble. La **clé primaire** identifie une ligne de façon "
              "unique. La **clé étrangère** est une colonne qui pointe vers la clé primaire "
              "d'une autre table, et c'est elle qui relie les tables entre elles."),
            ul("Ne jamais répéter une information dans deux tables : elle finira par diverger",
               "Une donnée calculable ne se stocke pas, elle se recalcule",
               "Une colonne contient une seule valeur, jamais une liste séparée par des virgules"),
            p("Cette troisième règle a un nom, la première forme normale, et elle se justifie "
              "très simplement : le jour où vous devrez chercher un élément dans la liste, "
              "aucune requête ne vous aidera."),
        ),

        chapter('select', 'Interroger avec SELECT',
            p("SQL est déclaratif : on décrit **ce qu'on veut**, pas comment l'obtenir. Le moteur "
              "choisit lui-même le chemin d'exécution."),
            code("SELECT nom, moyenne\n"
                 "FROM etudiants\n"
                 "WHERE moyenne >= 10\n"
                 "ORDER BY moyenne DESC\n"
                 "LIMIT 10;"),
            p("Les clauses s'écrivent dans un ordre imposé — SELECT, FROM, WHERE, GROUP BY, "
              "HAVING, ORDER BY, LIMIT — mais le moteur ne les exécute pas dans cet ordre. Il "
              "commence par FROM, filtre avec WHERE, puis regroupe, et ne choisit les colonnes "
              "qu'ensuite. Ce décalage explique pourquoi un alias défini dans le SELECT n'est "
              "pas utilisable dans le WHERE."),
        ),

        chapter('jointures', 'Jointures et agrégats',
            p("Une jointure rassemble des lignes de plusieurs tables selon une correspondance de "
              "clés. C'est l'opération qui rend le modèle relationnel utile."),
            code("SELECT e.nom, c.titre, i.note\n"
                 "FROM inscriptions i\n"
                 "JOIN etudiants e ON e.id = i.etudiant_id\n"
                 "JOIN cours     c ON c.id = i.cours_id\n"
                 "WHERE i.note IS NOT NULL;"),
            p("`JOIN` ne garde que les lignes ayant une correspondance des deux côtés. "
              "`LEFT JOIN` garde toutes les lignes de gauche et met `NULL` à droite quand rien "
              "ne correspond — c'est ce qu'il faut pour lister *tous* les étudiants, y compris "
              "ceux qui ne sont inscrits à rien."),
            code("SELECT c.titre, COUNT(*) AS inscrits, AVG(i.note) AS moyenne\n"
                 "FROM cours c\n"
                 "LEFT JOIN inscriptions i ON i.cours_id = c.id\n"
                 "GROUP BY c.titre\n"
                 "HAVING COUNT(*) > 5;"),
            p("`WHERE` filtre les lignes **avant** le regroupement, `HAVING` filtre les groupes "
              "**après**. Confondre les deux donne soit une erreur, soit un résultat faux et "
              "silencieux, ce qui est pire."),
        ),

        chapter('integrite', 'Intégrité et transactions',
            p("Une transaction regroupe plusieurs opérations en un tout indivisible : soit "
              "toutes réussissent, soit aucune. Sans cela, un virement interrompu au mauvais "
              "moment débiterait un compte sans créditer l'autre."),
            code("BEGIN;\n"
                 "UPDATE comptes SET solde = solde - 50000 WHERE id = 1;\n"
                 "UPDATE comptes SET solde = solde + 50000 WHERE id = 2;\n"
                 "COMMIT;"),
            ul("**Atomicité** : tout ou rien",
               "**Cohérence** : les contraintes restent vérifiées",
               "**Isolation** : les transactions concurrentes ne se marchent pas dessus",
               "**Durabilité** : une fois validé, c'est écrit pour de bon"),
            p("Ces quatre propriétés forment l'acronyme ACID, et elles sont la raison pour "
              "laquelle on confie de l'argent à une base de données."),
        ),
    ),

    course(
        'culture-numerique-et-securite',
        'Culture numérique et sécurité en ligne',
        "Comment fonctionnent vraiment Internet, les mots de passe et les arnaques — "
        "et ce qu'on peut faire concrètement pour se protéger.",
        'Informatique', 'HIGH_SCHOOL',

        chapter('internet', 'Comment Internet fonctionne',
            p("Internet n'est pas un lieu, c'est un accord : des millions de machines qui "
              "acceptent de parler le même protocole. Un message y voyage découpé en **paquets** "
              "qui peuvent emprunter des chemins différents et sont réassemblés à l'arrivée."),
            ul("Une **adresse IP** identifie une machine sur le réseau",
               "Le **DNS** traduit un nom lisible (`edunova.tg`) en adresse IP",
               "**HTTP** transporte les pages web ; **HTTPS** est le même protocole chiffré",
               "Un **serveur** répond, un **client** demande — votre téléphone est un client"),
            p("Le cadenas de la barre d'adresse signifie que la conversation est chiffrée entre "
              "votre appareil et le site. Il ne dit **rien** sur l'honnêteté du site lui-même : "
              "un site d'arnaque peut parfaitement avoir un cadenas."),
        ),

        chapter('mots-de-passe', 'Mots de passe et comptes',
            p("La longueur d'un mot de passe compte plus que sa complexité. Une phrase de quatre "
              "mots ordinaires est plus difficile à casser qu'un mot court truffé de symboles, "
              "et infiniment plus facile à retenir."),
            ul("Un mot de passe **différent par site** : la fuite de l'un ne compromet pas les autres",
               "L'**authentification à deux facteurs** partout où elle existe — c'est la seule protection qui survit à une fuite",
               "Un **gestionnaire de mots de passe** vaut mieux qu'un carnet, et bien mieux qu'une mémoire"),
            p("Pourquoi un mot de passe réutilisé est-il si dangereux ? Parce que les attaquants "
              "ne devinent pas : ils prennent les millions d'identifiants fuités d'un site "
              "quelconque et les essaient ailleurs, automatiquement. Cela s'appelle le "
              "*credential stuffing*, et ça ne demande aucune compétence."),
        ),

        chapter('arnaques', 'Reconnaître une arnaque',
            p("L'hameçonnage ne s'attaque pas à la technique mais à l'attention. Un message "
              "crée l'urgence, et l'urgence fait sauter la vérification."),
            ul("Une **urgence** artificielle : « votre compte sera fermé aujourd'hui »",
               "Une **adresse** presque juste : `orange-tg.net` au lieu de `orange.tg`",
               "Une demande de **code reçu par SMS** — aucun service légitime ne le demande",
               "Une offre **trop avantageuse** pour être vraie",
               "Un lien qui n'affiche pas la même adresse que celle vers laquelle il pointe"),
            quote("Règle générale : ne cliquez pas le lien du message, ouvrez vous-même le site "
                  "ou l'application. L'arnaque a besoin de son propre lien pour fonctionner."),
            p("Pour le mobile money en particulier : un code de confirmation est une **signature**. "
              "Le communiquer revient à signer un retrait. Personne du service client n'en a besoin."),
        ),

        chapter('donnees', 'Données personnelles et empreinte',
            p("Tout service gratuit se paie d'une façon ou d'une autre, et le plus souvent en "
              "données. Ce n'est pas nécessairement un piège, mais c'est une transaction dont "
              "il vaut mieux connaître les termes."),
            ul("Vérifiez quelles **permissions** une application demande, et si elles ont un rapport avec sa fonction",
               "Ce qui est publié en ligne est difficile à retirer : copies, captures, archives",
               "Les paramètres de confidentialité par défaut sont rarement les plus protecteurs"),
            p("Une question utile avant chaque publication : est-ce que cela me poserait un "
              "problème si un recruteur, un professeur ou ma famille le lisait dans cinq ans ?"),
        ),
    ),
]
