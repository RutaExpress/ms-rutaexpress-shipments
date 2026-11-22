package com.rutaexpress.shipments;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// test de humo (integración): arranca Spring completo, sin Oracle
@SpringBootTest
class MsRutaexpressShipmentsApplicationTests {

    // DataSource falso (mock): Spring cree que hay base de datos
    @MockitoBean
    private DataSource dataSource;

    // pasa si el contexto arranca: entidad, repository y su consulta bien armados
    @Test
    void contextLoads() {
    }
}
