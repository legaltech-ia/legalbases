-- El aviso de vigencia necesita saber de que articulo es el nodo: sin esto, legal se
-- queda con el primer nodo de la norma y marca la ley entera por un articulo modificado.
-- La designacion, como en `articles.article_label`; `article_number` alli es @Deprecated.
ALTER TABLE legal_bases.legal_nodes
    ADD COLUMN IF NOT EXISTS article_label VARCHAR(50);
