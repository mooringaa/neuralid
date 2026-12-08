import { useState } from 'react';
import { isValidParticipantCode } from '../services/participantCode';
import { CodeEntryBuffer } from '../logging/CodeEntryBuffer';

// onAccept(code, codeEntryEvents): codeEntryEvents = kod yazılırken tamponlanan olaylar
// (tuş kategorileri; kodun kendisi değil). App girişi yapar ve bunları CODE_ENTRY oturumuna gönderir.
// busy: giriş isteği sürüyor. error: giriş hatası (ör. kod geçersiz). notice: bilgi (ör. süre doldu).
// Başarısız denemeden sonra tampon sıfırlanmaz: düzeltmeler de doğal yazma davranışının parçası.
function ConsentScreen({ onAccept, busy = false, error = null, notice = null }) {
  const [checked, setChecked] = useState(false);
  const [code, setCode] = useState('');
  // Ekran ömrü boyunca tek tampon ("Değiştir" ekranı yeniden kurar, tampon da sıfırlanır)
  const [buffer] = useState(() => new CodeEntryBuffer());

  const codeValid = isValidParticipantCode(code);
  // Boşken hata gösterme; kullanıcı bir şey yazıp kural dışı kalırsa göster
  const showCodeError = code.trim() !== '' && !codeValid;

  function handleSubmit(e) {
    e.preventDefault();
    if (!checked || !codeValid || busy) return;
    // Kod yazıldığı gibi gönderilir; tire/harf düzeltmesini backend yapar
    onAccept(code, buffer.snapshot());
  }

  return (
    <form className="consent" onSubmit={handleSubmit} noValidate>
      <h2>Katılım Onayı</h2>
      {notice && <p className="status" role="status">{notice}</p>}
      <p>
        Bu çalışma, problem çözerken nasıl davrandığınızı (yazma, silme,
        duraklama gibi) inceleyerek bir "bilişsel imza" oluşturmayı amaçlar.
      </p>
      <ul className="consent-list">
        <li>Adınız, e-postanız veya IP adresiniz kaydedilmez; size verilen katılımcı kodu kimliğinizin yerine geçer.</li>
        <li>Yazdığınız cevaplar, tuşlar ve fare hareketleri kaydedilir; katılımcı kodunuzun kendisi kaydedilmez.</li>
        <li>Veriler yalnızca akademik amaçla kullanılır.</li>
        <li>İstediğiniz zaman çalışmadan ayrılabilirsiniz.</li>
      </ul>

      <div className="field">
        <label className="field-label" htmlFor="participant-code">Katılımcı kodu</label>
        <input
          id="participant-code"
          className="text-input"
          type="text"
          value={code}
          onChange={(e) => setCode(e.target.value)}
          onKeyDown={(e) => buffer.keyDown(e.key, e.repeat)}
          onKeyUp={(e) => buffer.keyUp(e.key)}
          placeholder="ör. K7QF-M2XP-9DTA"
          maxLength={40}
          autoComplete="off"
          autoCapitalize="characters"
          spellCheck={false}
          aria-invalid={showCodeError ? true : undefined}
          aria-describedby={showCodeError ? 'participant-code-hint participant-code-error' : 'participant-code-hint'}
        />
        <p id="participant-code-hint" className="field-hint">
          Kodu araştırmacı verir; kâğıtta yazdığı gibi, tirelerle yazın. Adınızı yazmayın.
        </p>
        {showCodeError && (
          <p id="participant-code-error" className="field-hint status-error" role="alert">
            Kod 12 karakterden oluşur (tireler hariç), ör. K7QF-M2XP-9DTA.
          </p>
        )}
      </div>

      <label className="checkbox-row" htmlFor="consent-checkbox">
        <input
          id="consent-checkbox"
          type="checkbox"
          checked={checked}
          onChange={(e) => setChecked(e.target.checked)}
        />
        <span>Bilgilendirmeyi okudum ve katılmayı kabul ediyorum.</span>
      </label>
      {error && <p className="status status-error form-error" role="alert">{error}</p>}
      <button type="submit" className="btn-primary" disabled={!checked || !codeValid || busy}>
        {busy ? 'Giriş yapılıyor...' : 'Başla'}
      </button>
    </form>
  );
}

export default ConsentScreen;
