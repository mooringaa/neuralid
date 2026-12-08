// Katılımcı kodu: araştırmacının verdiği 12 karakterlik Crockford base32 kod, ör. K7QF-M2XP-9DTA.
// Kimlik backend'de, kodun HMAC'iyle eşlenir; burada yalnızca giriş öncesi biçim kontrolü var.
// Kural backend'deki ParticipantCodes.normalize ile aynı olmalı.

export const CODE_ALPHABET = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';
export const CODE_LENGTH = 12;

// Kanonik biçim: tiresiz, boşluksuz, büyük harf; Crockford düzeltmesi (O → 0, I/L → 1).
// Geçersizse null. toUpperCase locale'siz: Türkçe locale'de "i" -> "İ" olurdu.
export function normalizeParticipantCode(raw) {
  const s = String(raw ?? '').toUpperCase().replace(/[-\s]/g, '');
  let out = '';
  for (const c of s) {
    const mapped = c === 'O' ? '0' : c === 'I' || c === 'L' ? '1' : c;
    if (!CODE_ALPHABET.includes(mapped)) return null;
    out += mapped;
  }
  return out.length === CODE_LENGTH ? out : null;
}

export function isValidParticipantCode(raw) {
  return normalizeParticipantCode(raw) !== null;
}

// Ekranda gösterim: kod gizli bilgi olduğu için yalnızca son 4 karakter (ör. ••••-••••-9DTA)
export function maskParticipantCode(raw) {
  const code = normalizeParticipantCode(raw);
  return code ? `••••-••••-${code.slice(-4)}` : '';
}
