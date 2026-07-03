-- Mensagens trocadas enquanto a teleconsulta está ao vivo ficam marcadas com a sessão. Assim a
-- conversa do prontuário sinaliza depois qual trecho foi falado dentro do vídeo. O backend carimba
-- (enquanto a sala está LIVE); o cliente não decide. Nulo para as mensagens fora de teleconsulta.

ALTER TABLE message
    ADD COLUMN telemedicine_session_id UUID REFERENCES telemedicine_session (id);

CREATE INDEX idx_message_telemedicine_session ON message (telemedicine_session_id);
