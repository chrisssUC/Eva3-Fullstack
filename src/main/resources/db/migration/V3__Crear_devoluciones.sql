CREATE TABLE devoluciones (
    id BIGINT NOT NULL AUTO_INCREMENT,
    pedido_id BIGINT NOT NULL,
    detalle_pedido_id BIGINT NOT NULL,
    usuario_id BIGINT NOT NULL,
    fecha DATETIME(6) NOT NULL,
    cantidad INT NOT NULL,
    precio_unitario DECIMAL(12, 2) NOT NULL,
    monto DECIMAL(12, 2) NOT NULL,
    motivo VARCHAR(500),
    PRIMARY KEY (id),
    CONSTRAINT fk_devoluciones_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos (id),
    CONSTRAINT fk_devoluciones_detalle FOREIGN KEY (detalle_pedido_id) REFERENCES detalles_pedido (id),
    CONSTRAINT fk_devoluciones_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT chk_devoluciones_cantidad CHECK (cantidad > 0),
    CONSTRAINT chk_devoluciones_monto CHECK (monto > 0)
);
