-- Nullable a proposito: una norma que nadie ha catalogado no tiene rama, y eso no es un error.
ALTER TABLE legal_bases.national_norms ADD COLUMN branch_of_law varchar(40);

COMMENT ON COLUMN legal_bases.national_norms.branch_of_law IS
    'Rama del derecho, en el vocabulario que declara el catalogador en el bundle OKF, '
    'skills/agentes/NORM_CATALOGUER.yaml: civil, penal, laboral, familia, administrativo, '
    'policivo, tributario, comercial, constitucional. Que cerebro atiende cada una se declara '
    'en brains/plataforma-legaltech/ramas.yaml. Nula = sin catalogar.';
