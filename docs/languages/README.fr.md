<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="../../app/branding/ChargeXplorer-on-dark.png">
    <img src="../../app/branding/ChargeXplorer-on-light.png" alt="ChargeXplorer par VantoPlus" width="535">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/VantoPlus/ChargeXplorer/releases"><img src="../images/download-fr.svg" width="365" alt="Télécharger ChargeXplorer 0.9.0"></a><br>
  <strong>Public Preview · Android 8.0 ou version ultérieure · APK</strong><br>
  9 langues · Fonctionne hors ligne · <a href="../../LICENSE">Licence MIT</a>
</p>

🌐 [English](../../README.md) · [Deutsch](README.de.md) · **Français** · [Español](README.es.md) · [Português](README.pt.md) · [Русский](README.ru.md) · [简体中文](README.zh.md) · [한국어](README.ko.md) · [日本語](README.ja.md)

**0.9.0** · Exportez tout l’historique avant la mise à jour. Les anciennes versions ne lisent pas les nouvelles entrées. Recherchez les mises à jour sous ⓘ. La connexion au véhicule reste expérimentale.

[CSV · Import / Export](../CSV.md)

# ChargeXplorer · Une recharge adaptée à votre heure de départ

À quelle heure lancer la recharge pour atteindre 90 % au réveil ? Combien coûtera-t-elle et quelle part de l’énergie achetée sera stockée dans la batterie ?

**ChargeXplorer** vous aide à choisir l’intensité et le départ différé pour une recharge en courant alternatif. Le journal permet de suivre les recharges AC et DC, de comparer les coûts et d’estimer les pertes. La saisie manuelle fonctionne sur Android sans connexion au véhicule.

## De 70 à 90 % en une nuit

Vous partez dans dix heures, mais le minuteur ne permet de différer le départ que de quatre heures. Quelle intensité choisir ?

![Trois intensités avec le délai de démarrage et l’heure de fin prévue](../images/plan-fr.png)

Dans cet exemple, ChargeXplorer propose **10 A avec un départ différé de quatre heures**. La recharge dure 5 h 34. Il reste 26 minutes avant le départ.

Comparez les deux réglages voisins. À 8 A avec trois heures de décalage, la recharge se termine trois minutes avant le départ. À 12 A avec quatre heures de décalage, la marge passe à 1 h 22.

Indiquez les caractéristiques de la batterie et du réseau, l’intensité maximale admissible par phase en régime permanent et les réglages disponibles sur le chargeur. **Réglez vous-même l’intensité et le minuteur.** L’application ne commande pas la recharge et ne vérifie pas l’installation électrique. Le calcul suppose une puissance constante. Le froid ou une baisse de puissance en fin de charge peuvent allonger la durée.

## Combien a coûté la recharge ?

Dans **Recharge**, enregistrez le début et la fin de la session. Vous avez déjà quitté la borne ? Vous pouvez saisir la date et les heures réelles après coup.

- **Avec les relevés du compteur**, entrez les index avant et après la recharge. La différence correspond à l’énergie prélevée sur le réseau.
- **Avec un simple reçu**, indiquez le tarif et le montant de l’énergie, hors stationnement et autres frais. À 0,35 BYN par kWh, 11,90 BYN correspondent à 34 kWh.

## Où sont passés les 4 kWh ?

*Illustrations de l’interface 0.9.0 avec des données fictives. Les autres captures montrent une version antérieure.*

Choisissez AC ou DC, puis le lieu de recharge. À domicile, relevez le compteur avant et après la recharge et, si possible, l’énergie fournie par la borne. Sur une borne publique, saisissez les kWh du reçu. Les pertes côté réseau restent inconnues.

![Type de recharge](../images/types-fr.png)

Le compteur indique 40 kWh, la borne fournit 38 kWh et le véhicule signale un gain de 36 kWh. On perd 2 kWh jusqu’à la sortie de la borne, puis 2 kWh jusqu’à la batterie. Au total, cela représente 4 kWh, soit 10 % de l’énergie prélevée.

![Bilan](../images/losses-fr.png)

Pourquoi cet écart dans la seconde colonne ? Pour une batterie de 60 kWh avec un SOH de 98 %, passer de 20 à 80 % de charge donne un gain estimé de 35,28 kWh. Comparez cette valeur au relevé du véhicule. Chaque pourcentage se rapporte à l’énergie en entrée de l’étape.

**Historique · Modifier**

Corrigez un relevé dans l’historique et comparez les résultats avant d’enregistrer. Filtrez par type de recharge ou par période, puis exportez en CSV. L’aperçu de l’import indique le nombre de doublons ignorés.

Dans **Historique**, filtrez par courant alternatif (AC) ou continu (DC). Enregistrez les tarifs de chaque véhicule ou ajustez le prix pour une seule recharge.

## Comparer les pertes

Dans **Analyse**, comparez les pertes selon la charge initiale, la température extérieure ou la durée de recharge. Chaque point représente une session. Les résultats AC et DC sont présentés séparément.

![Estimation des pertes pour les recharges AC et DC terminées](../images/analysis-fr.png)

*Les captures présentent des données et des tarifs fictifs.*

## Premiers pas

1. Téléchargez l’APK depuis [Releases](https://github.com/VantoPlus/ChargeXplorer/releases) et installez-le sur Android 8.0 ou une version ultérieure.
2. Au premier lancement, choisissez **Settings → Language → Français**.
3. Dans Paramètres, choisissez le véhicule, la devise et les tarifs. La devise est indicative, sans conversion des montants.
4. Ouvrez **Calcul du courant** pour planifier une recharge ou **Recharge** pour l’enregistrer.

## Données et autorisations

Les profils et le journal restent sur votre appareil. Les notifications facultatives permettent de retrouver la recharge en cours. L’accès réseau sert à lire les données via une connexion ADB locale facultative.

**La prise en charge d’ADB est expérimentale.** Utilisez-la uniquement à l’arrêt, véhicule stationné, avec l’accord du propriétaire. La compatibilité avec les différents modèles et micrologiciels reste à confirmer.

Vérifiez les fichiers CSV et les rapports de diagnostic avant de les partager. Ils peuvent contenir kilométrage, historique, paiements et informations sur l’appareil. À partir d’Android 10, la création d’un rapport peut enregistrer automatiquement une copie dans Téléchargements.

---

[Compilation et tests](../../README.md#build-and-test) · [Licence MIT](../../LICENSE) · [Conditions d’utilisation des visuels](../../app/BRANDING.md) · **VantoPlus**
