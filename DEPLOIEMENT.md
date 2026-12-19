# Déploiement du backend Courvoiturage (Render ou Koyeb + Supabase)

En local, **rien ne change** : `application.properties` (MySQL, Gmail SMTP, dossier `uploads/`)
fonctionne comme avant. En production, on active le profil `prod` (`application-prod.properties`),
qui lit toute sa configuration dans des **variables d'environnement**.

| Élément        | Local (dev)                 | Production (`prod`)                 |
|----------------|-----------------------------|-------------------------------------|
| Base de données| MySQL `localhost:3306`      | Supabase (PostgreSQL)               |
| Fichiers       | dossier `uploads/`          | Supabase Storage (bucket public)    |
| Emails         | Gmail SMTP                  | API Gmail en HTTPS (Render bloque le SMTP) |
| CORS / liens   | `http://localhost:4200`     | `CORS_ALLOWED_ORIGINS` / `FRONTEND_URL` |

---

## 1. Supabase

1. Crée un projet sur https://supabase.com (région **Europe**, par ex. Frankfurt).
2. **Base de données** → bouton **Connect** → onglet **Session pooler** (compatible IPv4 — obligatoire sur Render).
   Tu obtiens quelque chose comme :
   `postgresql://postgres.abcdxyz:[MOT-DE-PASSE]@aws-0-eu-central-1.pooler.supabase.com:5432/postgres`
   Transforme-le en 3 variables :
   - `DATABASE_URL` = `jdbc:postgresql://aws-0-eu-central-1.pooler.supabase.com:5432/postgres?sslmode=require`
   - `DATABASE_USERNAME` = `postgres.abcdxyz`
   - `DATABASE_PASSWORD` = ton mot de passe de base
   Les tables sont créées automatiquement au 1er démarrage (`ddl-auto=update`).
3. **Storage** → **New bucket** → nom `courvoiturage` → coche **Public bucket**.
4. **Project Settings → API** :
   - `SUPABASE_URL` = `https://abcdxyz.supabase.co`
   - `SUPABASE_SERVICE_KEY` = la clé **service_role** (secrète ! seulement dans Render/Koyeb, jamais dans Angular ni sur GitHub)

## 2. API Gmail (emails)

1. https://console.cloud.google.com → crée un projet `courvoiturage`.
2. **APIs & Services → Library** → cherche **Gmail API** → **Enable**.
3. **Google Auth Platform / OAuth consent screen** → type **External** → nom `Courvoiturage`,
   ton email → dans **Audience**, ajoute ton Gmail comme **Test user**, puis clique **Publish app**
   (sinon le refresh token expire au bout de 7 jours).
4. **Clients → Create client** → type **Web application** → URI de redirection autorisée :
   `https://developers.google.com/oauthplayground` → note le **Client ID** et le **Client secret**.
5. https://developers.google.com/oauthplayground → ⚙️ (en haut à droite) → coche
   **Use your own OAuth credentials** → colle Client ID / Client secret.
6. À gauche, dans le champ en bas, saisis `https://www.googleapis.com/auth/gmail.send`
   → **Authorize APIs** → connecte-toi avec ton Gmail → accepte (« Advanced → Go to… » si avertissement).
7. **Exchange authorization code for tokens** → copie le **Refresh token** → `GMAIL_REFRESH_TOKEN`.

## 3. GitHub

Pousse le projet sur GitHub. `application.properties` (qui contient tes mots de passe) est
déjà dans `.gitignore` : il ne sera **pas** envoyé. Vérifie avec `git status` avant de pousser.

## 4a. Render

1. https://render.com → **New → Web Service** → connecte ton dépôt GitHub.
2. **Language / Runtime : Docker** (le `Dockerfile` est à la racine du projet).
3. **Instance type : Free**, région **Frankfurt**.
4. Ajoute les variables d'environnement (tableau ci-dessous), puis **Deploy**.
5. Ton API sera sur `https://courvoiturage-xxxx.onrender.com`.

> Offre gratuite : le service s'endort après 15 min sans visite ; la première requête suivante prend ~1 min.

## 4b. Koyeb (alternative, ne s'endort pas)

1. https://www.koyeb.com → **Create Web Service** → GitHub → ton dépôt.
2. **Builder : Dockerfile**, instance **Free**, région **Frankfurt**.
3. **Port exposé : 8000** et ajoute la variable `PORT=8000` (l'application écoute sur `PORT`).
4. Ajoute les mêmes variables d'environnement → **Deploy**.

## 5. Variables d'environnement

| Variable | Obligatoire | Exemple / rôle |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | déjà dans le Dockerfile | `prod` |
| `DATABASE_URL` | ✅ | `jdbc:postgresql://aws-0-eu-central-1.pooler.supabase.com:5432/postgres?sslmode=require` |
| `DATABASE_USERNAME` | ✅ | `postgres.abcdxyz` |
| `DATABASE_PASSWORD` | ✅ | mot de passe Supabase |
| `JWT_SECRET` | ✅ | chaîne aléatoire **≥ 32 caractères** (nouvelle, différente du local) |
| `GEMINI_API_KEYS` | ✅ | clés Gemini séparées par des virgules |
| `SUPABASE_URL` | ✅ | `https://abcdxyz.supabase.co` |
| `SUPABASE_SERVICE_KEY` | ✅ | clé service_role |
| `SUPABASE_BUCKET` | | `courvoiturage` (par défaut) |
| `GMAIL_CLIENT_ID` | ✅ | Client ID OAuth Google |
| `GMAIL_CLIENT_SECRET` | ✅ | Client secret OAuth Google |
| `GMAIL_REFRESH_TOKEN` | ✅ | refresh token (OAuth Playground) |
| `MAIL_FROM` | | `tirkihoussel@gmail.com` (le Gmail autorisé) |
| `MAIL_FROM_NAME` | | `Covoiturage` |
| `SUPPORT_EMAIL` | | email qui reçoit les messages de contact |
| `FRONTEND_URL` | ✅ | `https://courvoiturage.vercel.app` (liens des emails) |
| `CORS_ALLOWED_ORIGINS` | ✅ | `https://courvoiturage.vercel.app,https://*.vercel.app` |
| `GEMINI_MODEL` | | `gemini-3.6-flash` |
| `ASSISTANT_LIMIT_DAILY` | | `5` |
| `BOOST_PAIEMENT_SIMULE` | | `true` (test) |

## 6. Tester l'image Docker en local (optionnel)

```bash
docker build -t courvoiturage-backend .
docker run -p 8082:8082 --env-file .env courvoiturage-backend
```
(`.env` contient les variables ci-dessus ; il est ignoré par Git.)

## 7. Côté Angular (étape suivante)

- Remplacer `http://localhost:8082` par l'URL de Render/Koyeb (fichier `environment.prod.ts`).
- Les photos et les audios ont maintenant une **URL complète** (`https://...supabase.co/...`) :
  ne plus la préfixer par l'URL de l'API si elle commence déjà par `http`.
