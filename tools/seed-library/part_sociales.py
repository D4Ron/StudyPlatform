# -*- coding: utf-8 -*-
"""Économie, Commerce, Droit."""
from common import course, chapter, p, h, ul, quote, code, link

COURSES = [

    # ─────────────────────────── Économie ───────────────────────────

    course(
        'introduction-a-l-economie',
        "Introduction à l'économie",
        "Rareté, choix, marché, monnaie : le vocabulaire minimum pour comprendre une "
        "décision économique et lire l'actualité sans se faire raconter n'importe quoi.",
        'Économie', 'HIGH_SCHOOL',

        chapter('rarete', 'Rareté et coût d\'opportunité',
            p("L'économie part d'un constat simple : les ressources sont limitées et les besoins "
              "ne le sont pas. Il faut donc **choisir**, et tout choix a un prix."),
            p("Le **coût d'opportunité** est la valeur de ce à quoi on renonce. Une année d'études "
              "ne coûte pas seulement les frais d'inscription : elle coûte aussi le salaire qu'on "
              "n'a pas gagné pendant ce temps. C'est souvent la part la plus lourde, et celle "
              "qu'on oublie le plus."),
            ul("Toute ressource employée quelque part n'est plus disponible ailleurs",
               "Un choix « gratuit » n'existe pas : il existe des choix dont le coût est invisible",
               "Raisonner **à la marge** : la bonne question est « une unité de plus vaut-elle son coût ? », pas « est-ce bien en général ? »"),
        ),

        chapter('marche', 'Offre, demande et prix',
            p("Sur un marché, le prix résulte de la rencontre entre ce que les vendeurs acceptent "
              "de céder et ce que les acheteurs acceptent de payer."),
            ul("Quand le prix monte, la **demande** baisse et l'**offre** augmente",
               "Le **prix d'équilibre** est celui où les deux quantités coïncident",
               "Une pénurie fait monter le prix ; un surplus le fait baisser"),
            p("Un exemple local : le prix de la tomate à Lomé chute en pleine saison et grimpe "
              "en période sèche. Rien n'a changé du côté de la demande — c'est l'offre qui varie, "
              "et le prix est le signal qui répartit une quantité insuffisante."),
            p("C'est aussi pourquoi bloquer un prix par décret ne crée pas d'abondance : si le "
              "prix plafond est sous l'équilibre, la quantité offerte diminue et la pénurie "
              "s'installe — souvent accompagnée d'un marché parallèle."),
        ),

        chapter('monnaie', 'Monnaie et inflation',
            p("La monnaie remplit trois fonctions : unité de compte, intermédiaire d'échange, "
              "réserve de valeur. Sans elle, il faudrait trouver quelqu'un qui veut exactement "
              "ce que vous avez **et** possède exactement ce que vous voulez."),
            p("L'**inflation** est la hausse générale et durable des prix. Son effet le plus "
              "important est invisible au quotidien : elle réduit le pouvoir d'achat de l'argent "
              "épargné. À 5 % d'inflation, 100 000 F gardés sous le matelas n'achètent plus que "
              "l'équivalent de 95 000 F un an plus tard."),
            ul("Le **franc CFA** est arrimé à l'euro par une parité fixe, ce qui stabilise les prix à l'importation",
               "Un **taux d'intérêt réel** est le taux affiché moins l'inflation — c'est le seul qui compte",
               "Une hausse isolée de prix n'est pas de l'inflation : il faut une hausse générale et durable"),
        ),

        chapter('indicateurs', 'Lire les indicateurs',
            p("Le **PIB** mesure la valeur des biens et services produits dans un pays sur une "
              "année. C'est un indicateur utile et très incomplet, et il vaut mieux savoir "
              "pourquoi avant de s'en servir."),
            ul("Il ignore le **travail non rémunéré** — l'agriculture vivrière, le travail domestique",
               "Il ignore l'**économie informelle**, majoritaire dans beaucoup de pays",
               "Il compte comme positif ce qui répare un dégât : une catastrophe augmente le PIB",
               "Il ne dit rien de la **répartition** : une hausse peut ne concerner qu'une minorité"),
            p("D'où les indicateurs complémentaires : l'**IDH** ajoute santé et éducation, le "
              "**coefficient de Gini** mesure les inégalités. Un bon diagnostic en regarde "
              "toujours plusieurs."),
        ),
    ),

    course(
        'micro-economie-offre-et-demande',
        'Microéconomie : décisions et marchés',
        "Comment un consommateur, une entreprise et un marché prennent leurs décisions — "
        "et pourquoi les marchés réels s'écartent du modèle.",
        'Économie', 'UNIVERSITY',

        chapter('consommateur', 'Le choix du consommateur',
            p("Le modèle de base suppose un consommateur qui maximise sa satisfaction sous "
              "contrainte de budget. Ce n'est pas une description de la réalité, c'est un point "
              "de départ dont on mesure ensuite les écarts."),
            p("L'**utilité marginale décroissante** est son ressort principal : la deuxième part "
              "de riz apporte moins de satisfaction que la première, la cinquième encore moins. "
              "D'où la diversification des dépenses — l'argent va là où l'unité suivante rapporte le plus."),
            p("L'**élasticité-prix** mesure la sensibilité de la demande au prix. Elle est faible "
              "pour les produits de première nécessité, forte pour les biens substituables — ce "
              "qui explique qu'une taxe sur un produit sans substitut rapporte beaucoup et "
              "décourage peu."),
        ),

        chapter('entreprise', 'Coûts et production',
            p("Une entreprise distingue ce qui varie avec la production et ce qui n'en dépend pas."),
            ul("**Coûts fixes** : loyer, licences, amortissement — ils tombent même à production nulle",
               "**Coûts variables** : matières premières, énergie, main-d'œuvre à la tâche",
               "**Coût marginal** : ce que coûte l'unité supplémentaire"),
            code("Seuil de rentabilité :\n"
                 "quantité = coûts fixes / (prix de vente - coût variable unitaire)\n\n"
                 "Fixes 600 000 F, prix 2 500 F, variable 1 500 F :\n"
                 "600 000 / 1 000 = 600 unités par mois"),
            p("La règle de décision est marginale, pas moyenne : on produit une unité de plus "
              "tant que la recette qu'elle rapporte dépasse ce qu'elle coûte. Les coûts fixes "
              "déjà engagés — les *coûts irrécupérables* — ne doivent pas entrer dans la décision, "
              "même s'ils pèsent psychologiquement."),
        ),

        chapter('marches', 'Structures de marché et défaillances',
            p("La concurrence parfaite suppose de nombreux acteurs, un produit homogène et une "
              "information complète. Presque aucun marché réel ne remplit ces conditions."),
            ul("**Monopole** : un seul offreur, qui fixe son prix au-dessus du coût marginal",
               "**Oligopole** : quelques acteurs, dont les décisions dépendent les unes des autres",
               "**Concurrence monopolistique** : beaucoup d'offreurs, mais des produits différenciés"),
            p("Les **défaillances de marché** justifient l'intervention publique. Une "
              "**externalité** est un effet subi par un tiers sans compensation : l'atelier qui "
              "pollue la rivière ne paie pas le coût qu'il impose aux riverains, donc il pollue "
              "trop du point de vue collectif."),
            p("Autre cas : l'**asymétrie d'information**. Quand le vendeur d'une moto d'occasion "
              "en sait plus que l'acheteur, les bons produits se retirent du marché faute "
              "d'obtenir leur prix — le mécanisme décrit par Akerlof, qui explique l'utilité "
              "des garanties et des certifications."),
        ),
    ),

    course(
        'finances-personnelles',
        'Finances personnelles',
        "Budget, épargne, crédit et mobile money : décider de son argent avec méthode "
        "plutôt qu'au fil des besoins.",
        'Économie', 'HIGH_SCHOOL',

        chapter('budget', 'Tenir un budget',
            p("Un budget n'est pas une restriction, c'est une information. Sans lui, l'argent "
              "disparaît sans qu'on sache où — et ce sont presque toujours les petites dépenses "
              "répétées, pas les grandes, qui pèsent le plus."),
            ul("Notez **toutes** les dépenses pendant un mois, sans rien corriger",
               "Classez en fixes (loyer, transport, scolarité) et variables (nourriture, loisirs)",
               "Une règle de départ simple : 50 % besoins, 30 % envies, 20 % épargne — à ajuster, pas à appliquer aveuglément"),
            code("Exemple mensuel (F CFA)\n"
                 "Revenus                      120 000\n"
                 "  Loyer                       35 000\n"
                 "  Transport                   15 000\n"
                 "  Nourriture                  40 000\n"
                 "  Téléphone / données          5 000\n"
                 "  Divers                      10 000\n"
                 "Reste                         15 000"),
            p("Ce « reste » est la seule marge de manœuvre réelle. Tant qu'il n'est pas identifié, "
              "aucun projet d'épargne ne tient."),
        ),

        chapter('epargne', 'Épargne et intérêts composés',
            p("Épargner régulièrement une petite somme bat épargner beaucoup de temps en temps, "
              "pour une raison mathématique : les intérêts produisent eux-mêmes des intérêts."),
            code("10 000 F par mois à 5 % l'an :\n"
                 " 5 ans  ->  ~680 000 F   (versé : 600 000)\n"
                 "10 ans  -> ~1 550 000 F  (versé : 1 200 000)\n"
                 "20 ans  -> ~4 100 000 F  (versé : 2 400 000)"),
            p("Sur vingt ans, plus de 40 % du capital final vient des intérêts, pas des versements. "
              "Le facteur décisif est le **temps**, ce qui rend le fait de commencer tôt plus "
              "important que le montant de départ."),
            p("Avant tout projet, constituez un **fonds d'urgence** de trois mois de dépenses. "
              "Il ne rapporte rien, et c'est précisément ce qui évite de recourir à un crédit "
              "coûteux au premier imprévu."),
        ),

        chapter('credit', 'Crédit, tontine et mobile money',
            p("Un crédit avance du temps contre de l'argent. Ce qu'il coûte réellement se lit "
              "dans le **TEG** — le taux effectif global, qui inclut frais de dossier et "
              "assurance — et non dans la mensualité affichée."),
            ul("Comparez toujours des TEG, jamais des mensualités : allonger la durée réduit la mensualité et augmente le coût total",
               "Un crédit à la consommation à 20 % l'an coûte plus que ce que rapporte presque n'importe quel placement",
               "Un crédit qui finance un outil de travail se rembourse par ce qu'il produit ; un crédit de consommation, non"),
            p("La **tontine** reste très répandue et fonctionne bien : chacun verse, chacun reçoit "
              "la cagnotte à son tour. Sa force est sociale — l'engagement devant le groupe — et "
              "c'est aussi sa fragilité : tout repose sur la confiance, sans recours en cas de défaut."),
            p("Le **mobile money** a rendu les transferts accessibles, avec deux règles de "
              "prudence non négociables : ne jamais communiquer son code PIN, et vérifier le "
              "numéro du destinataire **avant** de valider, car un transfert envoyé au mauvais "
              "numéro est en pratique irrécupérable."),
        ),
    ),

    # ─────────────────────────── Commerce ───────────────────────────

    course(
        'comptabilite-generale',
        'Comptabilité générale',
        "Bilan, compte de résultat et partie double — lire les comptes d'une entreprise "
        "et comprendre ce qu'ils disent vraiment.",
        'Commerce', 'UNIVERSITY',

        chapter('principes', 'À quoi sert la comptabilité',
            p("La comptabilité traduit l'activité d'une entreprise en chiffres comparables d'une "
              "période à l'autre et d'une entreprise à l'autre. Elle répond à deux questions "
              "distinctes : **que possède-t-on et que doit-on ?** (le bilan) et **a-t-on gagné "
              "de l'argent ?** (le compte de résultat)."),
            ul("Le **bilan** est une photographie à une date donnée",
               "Le **compte de résultat** est un film sur une période",
               "Une entreprise peut être bénéficiaire et manquer de trésorerie — ce sont deux choses différentes"),
            p("Ce dernier point tue plus d'entreprises que les pertes. Vendre à crédit enregistre "
              "un produit sans encaisser : le résultat est bon, la caisse est vide, et les "
              "salaires tombent quand même."),
        ),

        chapter('partie-double', 'La partie double',
            p("Chaque opération est enregistrée deux fois, au **débit** d'un compte et au "
              "**crédit** d'un autre, pour un même montant. Ce n'est pas une complication "
              "administrative : c'est un mécanisme de détection d'erreur."),
            code("Achat de marchandises 500 000 F payé par banque :\n\n"
                 "  Débit  : Achats de marchandises   500 000\n"
                 "  Crédit : Banque                   500 000"),
            p("Puisque tout mouvement a une origine et une destination, la somme des débits doit "
              "toujours égaler celle des crédits. Un déséquilibre signale une erreur avec "
              "certitude — c'est la propriété qui a fait survivre ce système depuis le XVe siècle."),
            ul("Les comptes d'**actif** augmentent au débit",
               "Les comptes de **passif** augmentent au crédit",
               "Les **charges** au débit, les **produits** au crédit"),
        ),

        chapter('etats', 'Lire un bilan et un résultat',
            p("L'actif décrit ce que l'entreprise possède et **comment l'argent est employé** ; "
              "le passif décrit d'où il vient. Les deux s'équilibrent nécessairement."),
            code("ACTIF                        PASSIF\n"
                 "Immobilisations              Capital\n"
                 "Stocks                       Réserves / résultat\n"
                 "Créances clients             Emprunts\n"
                 "Trésorerie                   Dettes fournisseurs"),
            p("Quelques ratios racontent l'essentiel :"),
            ul("**Marge commerciale** = ventes − coût d'achat des marchandises vendues",
               "**Fonds de roulement** = ressources durables − emplois durables : le matelas pour financer le cycle d'exploitation",
               "**Besoin en fonds de roulement** = stocks + créances − dettes fournisseurs",
               "**Rentabilité** = résultat / capitaux investis"),
            p("Dans l'espace OHADA, le plan comptable **SYSCOHADA** fixe la nomenclature des "
              "comptes et la présentation des états. Deux entreprises de deux pays membres "
              "produisent ainsi des états directement comparables."),
        ),
    ),

    course(
        'creer-son-entreprise',
        'Créer et gérer une petite entreprise',
        "De l'idée au premier client : valider un besoin, calculer un prix, choisir un "
        "statut et tenir la trésorerie.",
        'Commerce', 'UNIVERSITY',

        chapter('idee', "Valider l'idée avant d'investir",
            p("La plupart des projets échouent non pas sur l'exécution mais parce que le besoin "
              "n'existait pas au prix proposé. La validation coûte peu et se fait **avant** la "
              "dépense, pas après."),
            ul("Décrivez le problème que vous résolvez, pour **qui** précisément",
               "Parlez à vingt clients potentiels — pas à vos amis, qui vous encourageront",
               "Demandez ce qu'ils font **aujourd'hui** pour résoudre ce problème : leur solution actuelle est votre vrai concurrent",
               "Cherchez un premier client payant avant de construire quoi que ce soit"),
            quote("Un compliment n'est pas une vente. La seule validation qui compte est "
                  "quelqu'un qui sort son argent."),
        ),

        chapter('prix', 'Fixer un prix et calculer son seuil',
            p("Trois méthodes, à croiser plutôt qu'à choisir : le prix par les coûts (majorer le "
              "coût de revient), par le marché (ce que pratiquent les concurrents), par la valeur "
              "(ce que le client économise ou gagne grâce à vous)."),
            code("Coût de revient unitaire\n"
                 "  matières                 1 200\n"
                 "  main-d'œuvre               800\n"
                 "  part des frais fixes       400\n"
                 "                        --------\n"
                 "                           2 400 F\n\n"
                 "Prix de vente 3 500 F  ->  marge 1 100 F (31 %)"),
            p("L'erreur la plus fréquente chez les débutants est d'oublier sa **propre "
              "rémunération** dans les coûts. Une activité qui ne paie pas celui qui la fait "
              "n'est pas rentable, elle est subventionnée par lui."),
        ),

        chapter('gestion', 'Statut, trésorerie et clients',
            p("Au Togo, le **Centre de formalités des entreprises** permet une immatriculation "
              "en quelques jours. Le statut d'**entreprenant**, prévu par l'Acte uniforme OHADA, "
              "offre des formalités allégées aux très petites activités."),
            ul("Séparez dès le premier jour le compte de l'entreprise et l'argent personnel",
               "Facturez avec un numéro, une date et des mentions claires — c'est ce qui rend une créance recouvrable",
               "Suivez la trésorerie **par semaine**, pas par mois : une entreprise meurt de manquer de liquidités, pas de faire des pertes",
               "Relancez les impayés tôt et poliment ; plus une créance vieillit, moins elle rentre"),
            p("Un tableau de trésorerie prévisionnel sur douze semaines, tenu honnêtement, "
              "prévient la quasi-totalité des crises de liquidité. Il ne demande qu'une feuille "
              "de calcul et une demi-heure par semaine."),
        ),
    ),

    # ───────────────────────────── Droit ─────────────────────────────

    course(
        'introduction-au-droit',
        'Introduction au droit',
        "Ce qu'est une règle de droit, d'où elle vient, comment elle s'applique — et "
        "comment lire un texte juridique sans se perdre.",
        'Droit', 'UNIVERSITY',

        chapter('regle', 'La règle de droit',
            p("Une règle de droit est générale, impersonnelle et **obligatoire** : son "
              "non-respect expose à une sanction organisée par l'État. C'est ce dernier trait "
              "qui la distingue d'une règle morale ou religieuse, qui peut être tout aussi "
              "contraignante socialement mais dont la sanction n'est pas étatique."),
            ul("**Générale** : elle vise des situations, pas des personnes nommées",
               "**Impersonnelle** : elle s'applique à quiconque se trouve dans la situation visée",
               "**Obligatoire** : sa violation est sanctionnée"),
            p("La grande division héritée du droit romain sépare le **droit public** — qui régit "
              "l'État et ses rapports avec les particuliers — du **droit privé**, qui régit les "
              "rapports entre particuliers. Elle détermine notamment quel juge est compétent."),
        ),

        chapter('sources', 'Les sources du droit',
            p("Les sources sont hiérarchisées : une norme inférieure ne peut contredire une "
              "norme supérieure, et c'est cette hiérarchie qui donne sa cohérence à l'ensemble."),
            ul("La **Constitution**, au sommet",
               "Les **traités et actes internationaux** régulièrement ratifiés",
               "La **loi**, votée par le Parlement",
               "Les **règlements** — décrets, arrêtés — qui exécutent la loi",
               "La **coutume**, la **jurisprudence** et la **doctrine**, à titre complémentaire"),
            p("Dans l'espace OHADA, les **Actes uniformes** occupent une place particulière : ils "
              "s'appliquent directement dans les dix-sept États membres et **priment** sur le "
              "droit national contraire. Une société commerciale togolaise est donc régie par le "
              "même texte qu'une société sénégalaise ou ivoirienne."),
            p("La **coutume** garde une place réelle en droit de la famille et en matière "
              "foncière dans plusieurs États d'Afrique de l'Ouest, dans les limites fixées par "
              "la loi et par les droits fondamentaux."),
        ),

        chapter('raisonnement', 'Lire un texte et raisonner',
            p("Le raisonnement juridique classique est un **syllogisme** : une règle (majeure), "
              "des faits (mineure), une conclusion. L'essentiel du travail consiste à qualifier "
              "correctement les faits — c'est-à-dire à décider de quelle catégorie juridique ils "
              "relèvent."),
            code("Majeure   : tout dommage causé par une faute oblige à réparation\n"
                 "Mineure   : X a causé un dommage à Y par sa négligence\n"
                 "Conclusion: X doit réparer le dommage subi par Y"),
            ul("**Qualifier** les faits est l'opération décisive : vol ou abus de confiance ? rupture abusive ou fin normale de contrat ?",
               "Identifier la **charge de la preuve** : en principe, c'est à celui qui allègue de prouver",
               "Vérifier les **délais** : une action prescrite est perdue quel que soit son bien-fondé"),
        ),
    ),

    course(
        'droit-du-travail-ohada',
        'Droit du travail et OHADA',
        "Contrat de travail, obligations réciproques, rupture et règlement des litiges, "
        "dans le cadre ouest-africain.",
        'Droit', 'UNIVERSITY',

        chapter('contrat', 'Le contrat de travail',
            p("Trois éléments caractérisent un contrat de travail : une **prestation**, une "
              "**rémunération** et un **lien de subordination**. C'est le troisième qui fait la "
              "différence — l'employeur donne des instructions, contrôle l'exécution et peut "
              "sanctionner."),
            p("Ce critère prime sur l'intitulé. Un contrat appelé « prestation de services » mais "
              "exécuté sous subordination peut être requalifié par le juge en contrat de travail, "
              "avec les conséquences qui s'attachent à cette qualification."),
            ul("Le **CDI** est la forme de droit commun, sans terme fixé",
               "Le **CDD** doit être écrit, motivé et limité dans le temps — à défaut il risque la requalification",
               "La **période d'essai** permet à chacun de rompre plus librement, dans les limites légales"),
        ),

        chapter('obligations', 'Obligations réciproques',
            p("Le contrat crée des obligations des deux côtés, et leur inexécution ouvre des "
              "recours symétriques."),
            ul("**Employeur** : fournir le travail convenu, payer le salaire aux échéances, "
               "assurer la sécurité, déclarer le salarié à la sécurité sociale",
               "**Salarié** : exécuter le travail avec loyauté, respecter les instructions et "
               "les horaires, préserver la confidentialité"),
            p("La **déclaration à la sécurité sociale** n'est pas une formalité négociable. Un "
              "salarié non déclaré perd sa couverture en cas d'accident du travail et ses droits "
              "à retraite, alors même qu'il a travaillé — et l'employeur engage sa responsabilité."),
        ),

        chapter('rupture', 'Rupture et litiges',
            p("La rupture obéit à des règles de fond et de forme, et les deux comptent : un "
              "licenciement justifié au fond peut être jugé abusif pour vice de procédure."),
            ul("**Démission** : à l'initiative du salarié, avec préavis",
               "**Licenciement** : il faut un motif réel et sérieux — économique ou personnel",
               "**Faute lourde ou grave** : elle prive des indemnités, mais doit être établie",
               "**Rupture d'un commun accord** : elle doit être libre et non déguiser un licenciement"),
            p("La procédure impose en général une convocation, un entretien au cours duquel le "
              "salarié s'explique, puis une notification écrite et motivée. Le motif énoncé dans "
              "la lettre fixe les limites du débat ultérieur : on ne peut pas en invoquer un "
              "autre devant le juge."),
            p("Les litiges relèvent de l'inspection du travail, qui tente d'abord une conciliation, "
              "puis du tribunal du travail. En matière commerciale, la **CCJA** — Cour commune de "
              "justice et d'arbitrage de l'OHADA — assure une interprétation uniforme des Actes "
              "uniformes dans tous les États membres."),
        ),
    ),
]
