-- Promo / discount is a flag on the line, with a negative amount (3 Dec 2026).
ALTER TABLE expense_items ADD COLUMN is_discount boolean NOT NULL DEFAULT false;

ALTER TABLE expense_items DROP CONSTRAINT expense_items_amount_minor_check;
ALTER TABLE expense_items ADD CONSTRAINT expense_items_amount_minor_check CHECK (
  (is_discount AND amount_minor < 0 AND NOT is_tax)
  OR ((NOT is_discount) AND amount_minor >= 0)
);
