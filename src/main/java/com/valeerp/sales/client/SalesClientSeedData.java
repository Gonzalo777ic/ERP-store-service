package com.valeerp.sales.client;

import java.util.List;

/**
 * Fixtures literales del seed de clientes de ventas. No viven en entidades.
 */
final class SalesClientSeedData {

    private SalesClientSeedData() {
    }

    record SectorDef(String code, String name, List<SubsectorDef> subsectors) {
    }

    record SubsectorDef(String code, String name) {
    }

    record ClientDef(
            String countryCode,
            String documentKind,
            String documentNumber,
            String legalName,
            String tradeName,
            String paternalSurname,
            String maternalSurname,
            String salespersonName,
            String sectorCode,
            String subsectorCode,
            String priceListCode,
            String orderType,
            String email,
            String code,
            String currencyCode,
            String paymentTermCode,
            String commerceMethod,
            String streetType,
            String streetName,
            String streetNumber,
            String apartment,
            String district,
            String observations
    ) {
    }

    static List<SectorDef> sectors() {
        return List.of(
                new SectorDef("RETAIL", "Retail / mostrador", List.of(
                        new SubsectorDef("RETAIL-LOC", "Tienda local"),
                        new SubsectorDef("RETAIL-CAD", "Cadena")
                )),
                new SectorDef("CORP", "Corporativo", List.of(
                        new SubsectorDef("CORP-PYME", "PyME"),
                        new SubsectorDef("CORP-ENT", "Empresa grande")
                )),
                new SectorDef("GOV", "Sector público", List.of(
                        new SubsectorDef("GOV-MUN", "Municipal"),
                        new SubsectorDef("GOV-MIN", "Ministerio / entidad")
                )),
                new SectorDef("EDU", "Educación", List.of(
                        new SubsectorDef("EDU-PRIV", "Privada"),
                        new SubsectorDef("EDU-PUB", "Pública")
                ))
        );
    }

    static List<ClientDef> clients() {
        return List.of(
                new ClientDef(
                        "PE", "DNI", "45678901", "Ana María Quispe", null,
                        "Quispe", "Huamán", "José Luis Paredes",
                        "RETAIL", "RETAIL-LOC", "ESTANDAR", "LOCAL",
                        "ana.quispe@demo.local", "CLI-ANA", "PEN", "CONTADO",
                        "RECEIPT_TO_INVOICE", "AV", "Arequipa", "1200", null, "Lince",
                        "Cliente demo retail contado"
                ),
                new ClientDef(
                        "PE", "DNI", "40123456", "Carlos Mendoza Ríos", null,
                        "Mendoza", "Ríos", "José Luis Paredes",
                        "RETAIL", "RETAIL-CAD", "ESTANDAR", "LOCAL",
                        "carlos.mendoza@demo.local", "CLI-CAR", "PEN", "NET15",
                        "RECEIPT_TO_INVOICE", "CAL", "Los Pinos", "45", "301", "Yanahuara",
                        "Cliente demo VIP crédito 15"
                ),
                new ClientDef(
                        "PE", "RUC", "20100066603", "Comercial Andina SAC", "Andina Market",
                        null, null, "José Luis Paredes",
                        "CORP", "CORP-ENT", "MAYORISTA", "LOCAL",
                        "ventas@andina-demo.local", "CLI-AND", "PEN", "NET30",
                        "INVOICE_TO_RECEIPT", "JR", "Lampa", "500", null, "Cercado de Lima",
                        "Mayorista demo"
                ),
                new ClientDef(
                        "PE", "RUC", "20555666779", "Panadería El Trigal SAC", "El Trigal",
                        null, null, "José Luis Paredes",
                        "RETAIL", "RETAIL-LOC", "ESTANDAR", "LOCAL",
                        "hola@trigal-demo.local", "CLI-TRI", "PEN", "NET15",
                        "RECEIPT_TO_INVOICE", "AV", "Brasil", "1500", null, "Magdalena",
                        "Cliente mixto retail"
                ),
                new ClientDef(
                        "PE", "RUC", "20666667777", "Municipalidad Demo Sur", null,
                        null, null, "José Luis Paredes",
                        "GOV", "GOV-MUN", "ESTANDAR", "LOCAL",
                        "compras@muni-demo.local", "CLI-MUN", "PEN", "NET45",
                        "INVOICE_TO_RECEIPT", "AV", "Grau", "100", null, "Chorrillos",
                        "Cliente sector público"
                ),
                new ClientDef(
                        "PE", "RUC", "20777778888", "Colegio San Marcos Demo SAC", "San Marcos Demo",
                        null, null, "José Luis Paredes",
                        "EDU", "EDU-PRIV", "ESTANDAR", "LOCAL",
                        "admin@sanmarcos-demo.local", "CLI-EDU", "PEN", "NET30",
                        "RECEIPT_TO_INVOICE", "CAL", "Universitaria", "1800", null, "San Miguel",
                        "Cliente educación privada"
                ),
                new ClientDef(
                        "PE", "DNI", "47890123", "María Elena Soto", null,
                        "Soto", "Vargas", "José Luis Paredes",
                        "CORP", "CORP-PYME", "ESTANDAR", "LOCAL",
                        "maria.soto@demo.local", "CLI-MES", "PEN", "CONTADO",
                        "RECEIPT_TO_INVOICE", "PSJE", "Las Flores", "12", null, "Miraflores",
                        "Contacto pyme contado"
                ),
                new ClientDef(
                        "PE", "RUC", "20999888777", "Export Andes SAC", "Export Andes",
                        null, null, "José Luis Paredes",
                        "CORP", "CORP-ENT", "MAYORISTA", "EXPORT",
                        "export@andes-demo.local", "CLI-EXP", "PEN", "NET45",
                        "INVOICE_TO_RECEIPT", "AV", "Elmer Faucett", "2800", "Alm 4", "Callao",
                        "Cliente exportación"
                )
        );
    }
}
