# neuralid

Problem çözme davranışından (yazma, silme, duraklama, fare) kişi bazlı "bilişsel imza"
çıkaran araştırma prototipi.

| Klasör | İçerik |
|---|---|
| `backend/` | Spring Boot API, PostgreSQL, özellik çıkarımı ve kişi bazlı doğrulama |
| `frontend/` | React + Vite katılımcı arayüzü |
| `analysis/` | Çevrimdışı değerlendirme (EER, ROC); ayrıntılar `analysis/README.md` |

## Yerelde çalıştırma

```bash
cp .env.example .env
# .env içinde NEURALID_CODE_PEPPER'ı doldurun:  openssl rand -base64 32
# Bu anahtarı yedekleyin: kaybolursa dağıtılmış bütün katılımcı kodları geçersiz olur.

docker compose up -d                     # PostgreSQL
cd backend && ./mvnw spring-boot:run     # http://localhost:8080
cd frontend && npm install && npm run dev  # http://localhost:5173 (/api backend'e proxy'lenir)
```

## Katılımcı kodları (araştırmacı)

Katılımcılar araştırmacının verdiği gizli bir kodla (ör. `K7QF-M2XP-9DTA`) giriş yapar.
Sistemde kodun kendisi değil, yalnızca HMAC'i saklanır; katılımcı kimliği koddan türetilmez.
Komutlar web sunucusu açmadan çalışır ve biter, çalışan bir backend'in yanında da kullanılabilir.
`backend/` klasöründen:

```bash
# 20 yeni katılımcı ve kod → CSV (participant_id,code)
./mvnw spring-boot:run -Dspring-boot.run.arguments="--issue-codes=20"
./mvnw spring-boot:run -Dspring-boot.run.arguments="--issue-codes=20 --codes-out=/guvenli/yer/kodlar.csv"

# Sızan kodu iptal et (o katılımcının açık girişleri de kapanır)
./mvnw spring-boot:run -Dspring-boot.run.arguments="--revoke-code=K7QF-M2XP-9DTA"

# Kodunu kaybeden katılımcıya yeni kod (eski kod iptal, önceki oturumları ona bağlı kalır)
./mvnw spring-boot:run -Dspring-boot.run.arguments="--reissue-code=<participant_id>"
```

- Kodlar terminale yazılmaz, yalnızca CSV'ye; var olan bir dosyanın üzerine yazılmaz.
- CSV, kodlarla katılımcı ID'leri arasındaki **tek anahtardır**. Güvenli bir yerde saklayın,
  repoya koymayın (`participant-codes-*.csv` gitignore'da).
- Kodu katılımcıya tireleriyle verin ve tirelerle yazmasını isteyin: kod girişi de tuş
  dinamiği olarak ölçülüyor, yazım biçimi oturumdan oturuma aynı kalmalı.
