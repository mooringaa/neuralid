import { test } from 'node:test';
import assert from 'node:assert/strict';
import { loginErrorMessage } from './authService.js';

test('giriş hata mesajları', () => {
  assert.match(loginErrorMessage({ status: 401 }), /Kod geçersiz/);
  assert.match(loginErrorMessage({ status: 429 }), /bir dakika/);
  assert.match(loginErrorMessage(new Error('ağ')), /Giriş yapılamadı/);
});
