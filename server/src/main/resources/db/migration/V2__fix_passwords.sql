-- Migrate existing passwords to BCrypt hashes
-- admin123 -> $2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi
-- super123 -> $2a$10$EixZaYVK1fsbw1ZfbX3OXePaWxn96p36PsrdJk2TqlGQS0n1H.cm2

UPDATE admin_user SET password = '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi'
WHERE password NOT LIKE '$2a$%';

UPDATE super_admin SET password = '$2a$10$EixZaYVK1fsbw1ZfbX3OXePaWxn96p36PsrdJk2TqlGQS0n1H.cm2'
WHERE password NOT LIKE '$2a$%';
