import { post } from './apiClient.js';

// Kimlik HttpOnly cookie'de: JavaScript token'ı hiç görmez, tarayıcı her /api isteğine ekler.

// Kod + onay ile giriş. Hata: ApiError (401 kod geçersiz, 429 çok deneme, 400 onay yok)
export async function login(code) {
  return post('/api/v1/auth/login', { code, consentGiven: true });
}

// Token'ı sunucuda siler ve cookie'yi temizler
export async function logout() {
  await post('/api/v1/auth/logout');
}

// Giriş hatasını katılımcıya gösterilecek mesaja çevirir
export function loginErrorMessage(err) {
  switch (err?.status) {
    case 401:
      return 'Kod geçersiz. Araştırmacının verdiği kodu kontrol edip tekrar deneyin.';
    case 429:
      return 'Çok fazla deneme yapıldı. Lütfen bir dakika sonra tekrar deneyin.';
    default:
      return 'Giriş yapılamadı. Bağlantınızı kontrol edip tekrar deneyin.';
  }
}
