-- Uma mensagem do prontuário pode carregar uma imagem (foto de lesão, exame) além do texto. O
-- binário vai para o storage S3-compatível, fora da raiz web (A05); aqui ficam só os metadados. O
-- texto passa a ser opcional: a mensagem vale por ter texto OU imagem (invariante no serviço).

ALTER TABLE message
    ALTER COLUMN content DROP NOT NULL,
    ADD COLUMN image_storage_key  VARCHAR(255),
    ADD COLUMN image_content_type VARCHAR(64),
    ADD COLUMN image_size_bytes   BIGINT;
