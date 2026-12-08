// Çalıştırma: npm test  (Node'un yerleşik test koşucusu; ek bağımlılık yok)
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { isValidParticipantCode, maskParticipantCode, normalizeParticipantCode } from './participantCode.js';

test('tire, boşluk ve büyük/küçük harf önemsiz', () => {
  assert.equal(normalizeParticipantCode(' k7qf-m2xp 9dta '), 'K7QFM2XP9DTA');
  assert.equal(normalizeParticipantCode('K7QFM2XP9DTA'), 'K7QFM2XP9DTA');
});

test('Crockford düzeltmesi: O -> 0, I/L -> 1 (backend ile aynı)', () => {
  assert.equal(normalizeParticipantCode('OoO0-IlLi-oooo'), '000011110000');
});

test('geçersiz kodlar', () => {
  for (const bad of ['', 'P07', 'K7QF-M2XP-9DT', 'K7QF-M2XP-9DTAB', 'K7QF-M2XP-9DTU', 'K7QF-M2XP-9DT!', 'Ç7QF-M2XP-9DTA', null, undefined]) {
    assert.equal(isValidParticipantCode(bad), false, String(bad));
  }
  assert.equal(isValidParticipantCode('k7qf-m2xp-9dta'), true);
});

test('maskeleme yalnızca son 4 karakteri gösterir', () => {
  assert.equal(maskParticipantCode('k7qf-m2xp-9dta'), '••••-••••-9DTA');
  assert.equal(maskParticipantCode('bozuk'), '');
});
