package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Logger;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import uy.carga.business.detection.DetectionKey;
import uy.carga.business.detection.ExcessWeightRule;
import uy.carga.business.detection.NoWaybillRule;
import uy.carga.business.detection.RouteDeviationRule;
import uy.carga.business.detection.UnauthorizedVehicleRule;
import uy.carga.domain.CargoType;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Defense;
import uy.carga.domain.Driver;
import uy.carga.domain.Industry;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.Locality;
import uy.carga.domain.Position;
import uy.carga.domain.UserRole;
import uy.carga.domain.Vehicle;
import uy.carga.domain.ViolationType;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;

/**
 * Juego de datos de prueba, en una sola transacción. No llama a Nominatim, GraphHopper ni a la PDI.
 *
 * Las guías llevan coordenadas del catálogo. Las que tienen vehículo también llevan plannedRoute:
 * un segmento recto entre las dos localidades. RouteRetryBean no mira routeNotice; vuelve a pedir
 * la ruta de toda guía con vehículo, coordenadas y plannedRoute nulo (como máximo cinco por
 * minuto). Con el segmento ya guardado, el reintento no tiene trabajo.
 *
 * Los casos de exceso usan la misma clave que ExcessWeightRule: EXCESS_WEIGHT más el id del
 * pesaje (DetectionKey.perFact), no la clave por vehículo y día. Esos pesajes caen en días
 * pasados y en matrículas que hoy no tienen un viaje ASSIGNED o IN_PROGRESS, que es lo único
 * que revisa WeighingPollerBean. Las matrículas con viaje hoy tienen PNC e ITV vigentes y el
 * pesaje del día dentro de tara más capacidad.
 *
 * La fórmula de matrículas y los 24 id de exceso coinciden con datos-prueba/generar-pesajes.py.
 */
@Stateless
public class TestDataSeedBean {

    private static final Logger LOG = Logger.getLogger(TestDataSeedBean.class.getName());

    static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    /** Empresa que solo crea este seed. Si ya está, no se vuelve a cargar nada. */
    static final String MARKER_RUT = "210000000001";

    static final int NEW_VEHICLES = 56;
    static final int PLATE_START = 1001;
    static final int WAYBILLS = 400;
    static final int HISTORICAL_WAYBILLS = 392;
    static final int EXCESS_CASES = 24;
    static final int OTHER_CASES = 22;

    private static final double EXCESS_TARE = 9_000d;
    private static final double EXCESS_CAPACITY = 6_000d;
    private static final double NORMAL_TARE = 14_000d;
    private static final double NORMAL_CAPACITY = 26_000d;

    private static final int[] EXCESS_DAYS_AGO = {15, 45, 90};
    private static final LocalTime[] EXCESS_TIMES = {
            LocalTime.of(8, 30), LocalTime.of(13, 15), LocalTime.of(17, 45)};

    /** Empresas de los 8 viajes de hoy: ninguna es la 0 ni la 7, que concentran los vehículos de exceso. */
    private static final int[] TODAY_COMPANIES = {1, 2, 3, 4, 5, 6, 8, 9};

    private static final String[] DEMO_PLATES = {"STP 4521", "STP 9999", "FIS-SEED-A", "FIS-SEED-B"};

    private static final String[] BRANDS = {"Scania", "Volvo", "Mercedes-Benz", "Iveco", "Volkswagen"};
    private static final String[] MODELS = {"R 450", "FH", "Actros", "S-Way", "Constellation"};

    private static final String[] DRIVER_NAMES = {
            "Carlos Rodríguez", "Ana Fernández", "Luis Martínez", "Sofía González", "Pedro Álvarez",
            "Lucía Romero", "Martín Suárez", "Valentina Castro", "Diego Pereira", "Camila Núñez",
            "Andrés Silva", "Florencia Díaz", "Javier Méndez", "Paula Cabrera", "Hernán Ortiz",
            "Natalia Paredes", "Gonzalo Vicente", "Elena Duarte", "Ramiro Acosta", "Bianca Ferreyra",
            "Santiago Correa", "Micaela Bentancur", "Facundo Olivera", "Renata Sosa", "Iván Techera",
            "Julieta Moreira", "Bruno Figueroa", "Agustina Ledesma", "Nicolás Cardozo", "Daniela Prieto",
            "Emilio Vargas", "Carolina Méndez", "Felipe Rivas", "Noelia Quintana", "Tomás Aguirre",
            "Pilar Domínguez", "Mateo Fagúndez", "Isabel Corbo"
    };

    /**
     * 14 empresas. Las dos primeras ya existen. El rubro principal sale de las guías: 6, 5, 4 y 2
     * empresas distintas no suman 14, así que tres empresas agropecuarias también declaran guías
     * en un segundo rubro (ver loadWaybills).
     */
    private static final CompanySpec[] COMPANIES = {
            spec("214567890012", "Transportes del Litoral S.A.", "12345", "Agropecuario", "Granos", "Industrial", "Contenedor"),
            spec("219876540013", "Transportes del Este S.A.", "67890", "Agropecuario", "Granos", "Comercial", "Carga general"),
            spec("210000000001", "Transportes del Norte S.A.", "RF15-001", "Agropecuario", "Granos", "Comercial", "Carga general"),
            spec("210000000002", "Transportes del Sur S.A.", "RF15-002", "Agropecuario", "Granos", null, null),
            spec("210000000003", "Transportes del Centro S.A.", "RF15-003", "Agropecuario", "Granos", null, "Ganado en pie"),
            spec("210000000004", "Transportes del Oeste S.A.", "RF15-004", "Agropecuario", "Granos", null, "Ganado en pie"),
            spec("210000000005", "Transportes Forestales del Litoral S.A.", "RF15-005", "Forestal", "Madera", null, null),
            spec("210000000006", "Transportes Forestales del Este S.A.", "RF15-006", "Forestal", "Madera", null, null),
            spec("210000000007", "Transportes Forestales del Norte S.A.", "RF15-007", "Forestal", "Madera", null, null),
            spec("210000000008", "Transportes Forestales del Plata S.A.", "RF15-008", "Forestal", "Madera", null, null),
            spec("210000000009", "Transportes Forestales del Río S.A.", "RF15-009", "Forestal", "Madera", null, null),
            spec("210000000010", "Transportes Industriales del Sur S.A.", "RF15-010", "Industrial", "Contenedor", null, null),
            spec("210000000011", "Transportes Industriales del Puerto S.A.", "RF15-011", "Industrial", "Contenedor", null, null),
            spec("210000000012", "Transportes Industriales del Este S.A.", "RF15-012", "Industrial", "Carga general", null, null)
    };

    private static final GeometryFactory GEOMETRY = new GeometryFactory(new PrecisionModel(), 4326);

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void load() {
        if (alreadyLoaded()) {
            LOG.info("Test data already loaded.");
            return;
        }
        // En una base creada cuando WaybillStatus tenía dos valores, el check quedó corto y
        // Hibernate no lo actualiza. Sin esto, IN_PROGRESS y FINISHED no entran y el central no despliega.
        alignWaybillStatuses();
        LocalDate today = LocalDate.now(URUGUAY);
        Map<String, Industry> industries = industries();
        Map<String, CargoType> cargoTypes = cargoTypes();
        List<Locality> localities = em.createQuery("select l from Locality l order by l.name", Locality.class)
                .getResultList();
        if (localities.size() < 2) {
            throw new IllegalStateException("the locality catalog is not loaded");
        }

        List<Company> companies = companies();
        Map<Long, List<Vehicle>> vehicles = vehicles(companies, today);
        Map<Long, List<Driver>> drivers = drivers(companies);
        profiles(companies, drivers);
        List<Waybill> todayTrips = waybills(companies, vehicles, drivers, industries, cargoTypes, localities, today);
        em.flush();
        cases(vehicles, today);
        em.flush();
        positions(todayTrips);
        LOG.info("Test data loaded for marker RUT " + MARKER_RUT + ".");
    }

    private void alignWaybillStatuses() {
        em.createNativeQuery("alter table waybill drop constraint if exists waybill_status_check").executeUpdate();
        em.createNativeQuery("""
                alter table waybill add constraint waybill_status_check
                check (status in ('PENDING_ASSIGNMENT', 'ASSIGNED', 'IN_PROGRESS', 'FINISHED'))
                """).executeUpdate();
    }

    private boolean alreadyLoaded() {
        Long found = em.createQuery("select count(c) from Company c where c.rut = :rut", Long.class)
                .setParameter("rut", MARKER_RUT)
                .getSingleResult();
        return found != null && found > 0;
    }

    private Map<String, Industry> industries() {
        Map<String, Industry> byName = new HashMap<>();
        for (Industry industry : em.createQuery("select i from Industry i", Industry.class).getResultList()) {
            byName.put(industry.getName(), industry);
        }
        for (CompanySpec spec : COMPANIES) {
            require(byName, spec.industry);
            if (spec.extraIndustry != null) {
                require(byName, spec.extraIndustry);
            }
        }
        return byName;
    }

    private Map<String, CargoType> cargoTypes() {
        Map<String, CargoType> byName = new HashMap<>();
        for (CargoType cargoType : em.createQuery("select c from CargoType c", CargoType.class).getResultList()) {
            byName.put(cargoType.getName(), cargoType);
        }
        for (CompanySpec spec : COMPANIES) {
            requireCargo(byName, spec.cargo);
            if (spec.extraCargo != null) {
                requireCargo(byName, spec.extraCargo);
            }
        }
        return byName;
    }

    private List<Company> companies() {
        List<Company> companies = new ArrayList<>();
        for (CompanySpec spec : COMPANIES) {
            Company company = em.createQuery("select c from Company c where c.rut = :rut", Company.class)
                    .setParameter("rut", spec.rut)
                    .getResultStream()
                    .findFirst()
                    .orElseGet(() -> {
                        Company created = new Company();
                        created.setName(spec.name);
                        created.setRut(spec.rut);
                        created.setRegistrationNumber(spec.registration);
                        em.persist(created);
                        return created;
                    });
            companies.add(company);
        }
        em.flush();
        return companies;
    }

    private Map<Long, List<Vehicle>> vehicles(List<Company> companies, LocalDate today) {
        Map<Long, List<Vehicle>> byCompany = new HashMap<>();
        for (Vehicle vehicle : em.createQuery("select v from Vehicle v order by v.id", Vehicle.class).getResultList()) {
            byCompany.computeIfAbsent(vehicle.getCompany().getId(), id -> new ArrayList<>()).add(vehicle);
        }
        for (int i = 0; i < NEW_VEHICLES; i++) {
            Company company = companies.get(i % companies.size());
            Vehicle vehicle = new Vehicle();
            vehicle.setCompany(company);
            vehicle.setLicensePlate(plate(i));
            vehicle.setBrand(BRANDS[i % BRANDS.length]);
            vehicle.setModel(MODELS[i % MODELS.length]);
            vehicle.setConfiguration(excessIndex(i) ? "Camion rigido" : "Camion + semirremolque");
            vehicle.setPncNumber("PNC-" + (2000 + i));
            if (excessIndex(i)) {
                vehicle.setTareWeightKg(EXCESS_TARE);
                vehicle.setLoadCapacityKg(EXCESS_CAPACITY);
                // La mitad con PNC vencido y la otra con ITV vencida. Ninguno sale hoy.
                if ((i / 7) % 2 == 0) {
                    vehicle.setPncValidUntil(today.minusDays(40));
                    vehicle.setItvValidUntil(today.plusMonths(8));
                } else {
                    vehicle.setPncValidUntil(today.plusYears(1));
                    vehicle.setItvValidUntil(today.minusDays(40));
                }
            } else {
                vehicle.setTareWeightKg(NORMAL_TARE);
                vehicle.setLoadCapacityKg(NORMAL_CAPACITY);
                vehicle.setPncValidUntil(today.plusYears(1));
                vehicle.setItvValidUntil(today.plusMonths(8));
            }
            em.persist(vehicle);
            byCompany.computeIfAbsent(company.getId(), id -> new ArrayList<>()).add(vehicle);
        }
        em.flush();
        return byCompany;
    }

    private Map<Long, List<Driver>> drivers(List<Company> companies) {
        Map<Long, List<Driver>> byCompany = new HashMap<>();
        for (Driver driver : em.createQuery("select d from Driver d order by d.id", Driver.class).getResultList()) {
            byCompany.computeIfAbsent(driver.getCompany().getId(), id -> new ArrayList<>()).add(driver);
        }
        for (int i = 0; i < DRIVER_NAMES.length; i++) {
            Company company = companies.get(i % companies.size());
            Driver driver = new Driver();
            driver.setCompany(company);
            driver.setName(DRIVER_NAMES[i]);
            driver.setNationalId(String.format("%08d", 45_000_001 + i));
            em.persist(driver);
            byCompany.computeIfAbsent(company.getId(), id -> new ArrayList<>()).add(driver);
        }
        em.flush();
        return byCompany;
    }

    private void profiles(List<Company> companies, Map<Long, List<Driver>> drivers) {
        for (Company company : companies) {
            String uid = "seed-citizen-" + company.getRut();
            if (profileExists(uid)) {
                continue;
            }
            CitizenProfile citizen = new CitizenProfile();
            citizen.setUid(uid);
            citizen.setName("Ciudadano " + company.getName());
            citizen.setEmail(uid + "@prueba.local");
            citizen.setRole(UserRole.CITIZEN);
            citizen.setCompany(company);
            em.persist(citizen);
        }
        for (List<Driver> fleet : drivers.values()) {
            for (Driver driver : fleet) {
                String uid = "seed-driver-" + driver.getNationalId();
                if (profileExists(uid)) {
                    continue;
                }
                CitizenProfile profile = new CitizenProfile();
                profile.setUid(uid);
                profile.setName(driver.getName());
                profile.setNationalId(driver.getNationalId());
                profile.setEmail(uid + "@prueba.local");
                profile.setRole(UserRole.DRIVER);
                profile.setCompany(driver.getCompany());
                em.persist(profile);
            }
        }
    }

    private boolean profileExists(String uid) {
        Long found = em.createQuery("select count(p) from CitizenProfile p where p.uid = :uid", Long.class)
                .setParameter("uid", uid)
                .getSingleResult();
        return found != null && found > 0;
    }

    private List<Waybill> waybills(List<Company> companies, Map<Long, List<Vehicle>> vehicles,
                                   Map<Long, List<Driver>> drivers, Map<String, Industry> industries,
                                   Map<String, CargoType> cargoTypes, List<Locality> localities, LocalDate today) {
        Random random = new Random(42);
        List<Waybill> todayTrips = new ArrayList<>();
        for (int n = 0; n < WAYBILLS; n++) {
            boolean todayTrip = n >= HISTORICAL_WAYBILLS;
            int todayIndex = n - HISTORICAL_WAYBILLS;
            int companyIndex = todayTrip ? TODAY_COMPANIES[todayIndex] : n % companies.size();
            CompanySpec spec = COMPANIES[companyIndex];
            Company company = companies.get(companyIndex);
            int sequence = n / companies.size();
            boolean extra = sequence % 5 == 0 && (spec.extraIndustry != null || spec.extraCargo != null);
            String industryName = extra && spec.extraIndustry != null ? spec.extraIndustry : spec.industry;
            String cargoName = extra && spec.extraCargo != null ? spec.extraCargo : spec.cargo;

            int originIndex = random.nextInt(localities.size());
            int destinationIndex = random.nextInt(localities.size() - 1);
            if (destinationIndex >= originIndex) {
                destinationIndex++;
            }
            Locality origin = localities.get(originIndex);
            Locality destination = localities.get(destinationIndex);
            int volumeKg = 8_000 + random.nextInt(18_000);
            int hour = 6 + random.nextInt(12);
            int minute = random.nextInt(60);

            WaybillStatus status = statusFor(n, todayTrip, todayIndex);
            Waybill waybill = new Waybill();
            waybill.setCompany(company);
            waybill.setIndustry(industries.get(industryName));
            waybill.setCargoType(cargoTypes.get(cargoName));
            waybill.setVolume(BigDecimal.valueOf(volumeKg).setScale(2));
            waybill.setTripDate(todayTrip ? today : today.minusDays(2 + (n % 178)));
            waybill.setOrigin(place(origin));
            waybill.setDestination(place(destination));
            waybill.setOriginLocality(origin);
            waybill.setDestinationLocality(destination);
            waybill.setOriginLatitude(origin.getLatitude());
            waybill.setOriginLongitude(origin.getLongitude());
            waybill.setDestinationLatitude(destination.getLatitude());
            waybill.setDestinationLongitude(destination.getLongitude());
            waybill.setStatus(status);
            waybill.setCreatedBy("seed-citizen-" + company.getRut());
            waybill.setCreatedAt(LocalDateTime.of(waybill.getTripDate(), LocalTime.of(hour, minute)));
            if (status != WaybillStatus.PENDING_ASSIGNMENT) {
                List<Vehicle> fleet = vehicles.get(company.getId());
                List<Driver> crew = drivers.get(company.getId());
                Vehicle vehicle = todayTrip ? healthy(fleet) : fleet.get(n % fleet.size());
                waybill.setVehicle(vehicle);
                waybill.setDriver(crew.get(n % crew.size()));
                // Segmento recto: alcanza para que el reintento no llame a GraphHopper. Las
                // posiciones de demostración se apoyan sobre esta misma línea.
                waybill.setPlannedRoute(GEOMETRY.createLineString(new Coordinate[] {
                        new Coordinate(origin.getLongitude(), origin.getLatitude()),
                        new Coordinate(destination.getLongitude(), destination.getLatitude())
                }));
            }
            em.persist(waybill);
            if (todayTrip && status == WaybillStatus.IN_PROGRESS) {
                todayTrips.add(waybill);
            }
        }
        return todayTrips;
    }

    private void cases(Map<Long, List<Vehicle>> vehicles, LocalDate today) {
        List<Vehicle> excess = excessVehicles(vehicles);
        List<Vehicle> healthy = healthyVehicles(vehicles);
        List<Waybill> finished = em.createQuery("""
                        select w from Waybill w
                        where w.status = :status and w.plannedRoute is not null and w.vehicle is not null
                        order by w.id
                        """, Waybill.class)
                .setParameter("status", WaybillStatus.FINISHED)
                .setMaxResults(OTHER_CASES)
                .getResultList();
        if (finished.size() < OTHER_CASES) {
            throw new IllegalStateException("not enough finished waybills for deviation cases");
        }
        List<InspectionCase> withDefense = new ArrayList<>();
        int index = 0;
        index = excessCases(excess, today, withDefense, index);
        // Los de habilitación van sobre los vehículos con PNC o ITV vencido. Esos no tienen viaje hoy,
        // así que el poller no los vuelve a abrir.
        index = activityCases(excess, today, ViolationType.VEHICULO_SIN_HABILITACION, UnauthorizedVehicleRule.RULE,
                withDefense, index);
        index = activityCases(healthy, today, ViolationType.VIAJE_SIN_GUIA, NoWaybillRule.RULE, withDefense, index);
        deviationCases(finished, today, withDefense, index);
        em.flush();
        for (InspectionCase inspectionCase : withDefense) {
            Defense defense = new Defense();
            defense.setInspectionCase(inspectionCase);
            defense.setText("La empresa revisó la guía y el pesaje del viaje. La carga declarada "
                    + "coincidía con el remito y se solicita dejar sin efecto la infracción.");
            em.persist(defense);
        }
    }

    private int excessCases(List<Vehicle> excess, LocalDate today, List<InspectionCase> withDefense, int index) {
        for (int n = 1; n <= EXCESS_CASES; n++) {
            Vehicle vehicle = excess.get((n - 1) % excess.size());
            int slot = (n - 1) / excess.size();
            LocalDate day = today.minusDays(EXCESS_DAYS_AGO[slot]);
            Instant detectedAt = day.atTime(EXCESS_TIMES[slot]).atZone(URUGUAY).toInstant();
            String weighingId = weighingId(n);
            InspectionCase inspectionCase = baseCase(vehicle, ViolationType.EXCESO_CARGA, statusAt(index), detectedAt);
            inspectionCase.setWaybill(finishedWaybillOn(vehicle, day));
            inspectionCase.setDetectionKey(excessDetectionKey(weighingId));
            inspectionCase.setEvidence("Vehículo " + vehicle.getLicensePlate() + " pesó 22000 kg el "
                    + day + " a las " + EXCESS_TIMES[slot] + " (pesaje " + weighingId
                    + "). Declarado: 15000 kg (tara 9000 kg + capacidad 6000 kg).");
            em.persist(inspectionCase);
            if (inspectionCase.getStatus() == InspectionCaseStatus.EN_DESCARGO) {
                withDefense.add(inspectionCase);
            }
            index++;
        }
        return index;
    }

    private int activityCases(List<Vehicle> fleet, LocalDate today, ViolationType type, String rule,
                              List<InspectionCase> withDefense, int index) {
        for (int n = 0; n < OTHER_CASES; n++) {
            Vehicle vehicle = fleet.get(n % fleet.size());
            // Días distintos por caso: la clave del motor incluye la matrícula y el día.
            LocalDate day = today.minusDays(50 + index);
            Instant detectedAt = day.atTime(10, 15).atZone(URUGUAY).toInstant();
            InspectionCase inspectionCase = baseCase(vehicle, type, statusAt(index), detectedAt);
            // Viaje sin guía no tiene guía por definición. El resto queda ligado a un viaje
            // finalizado de ese vehículo ese día, para que el reporte pueda filtrarlo.
            if (type != ViolationType.VIAJE_SIN_GUIA) {
                inspectionCase.setWaybill(finishedWaybillOn(vehicle, day));
            }
            inspectionCase.setDetectionKey(
                    DetectionKey.perVehicleAndDay(rule, vehicle.getLicensePlate(), day).value());
            inspectionCase.setEvidence(evidence(type, vehicle, day));
            em.persist(inspectionCase);
            if (inspectionCase.getStatus() == InspectionCaseStatus.EN_DESCARGO) {
                withDefense.add(inspectionCase);
            }
            index++;
        }
        return index;
    }

    private void deviationCases(List<Waybill> finished, LocalDate today, List<InspectionCase> withDefense, int index) {
        for (int n = 0; n < OTHER_CASES; n++) {
            Waybill waybill = finished.get(n);
            LocalDate day = today.minusDays(50 + index);
            Instant detectedAt = day.atTime(11, 40).atZone(URUGUAY).toInstant();
            InspectionCase inspectionCase = baseCase(waybill.getVehicle(), ViolationType.DESVIO_DE_RUTA,
                    statusAt(index), detectedAt);
            inspectionCase.setWaybill(waybill);
            inspectionCase.setDetectionKey(DetectionKey.perTrip(RouteDeviationRule.RULE, waybill.getId()).value());
            inspectionCase.setEvidence("Vehículo " + waybill.getVehicle().getLicensePlate()
                    + " se apartó de la ruta prevista de la guía " + waybill.getId()
                    + " (" + waybill.getOrigin() + " a " + waybill.getDestination() + ") el " + day + ".");
            em.persist(inspectionCase);
            if (inspectionCase.getStatus() == InspectionCaseStatus.EN_DESCARGO) {
                withDefense.add(inspectionCase);
            }
            index++;
        }
    }

    // El reporte separa las infracciones con guía de las que no la tienen. Exceso y habilitación
    // usan un viaje finalizado del vehículo en el día de la detección. Si ese día no hay uno, se
    // crea: copiando rubro, carga y localidades de otra guía de la empresa. No es de hoy ni queda
    // ASSIGNED o IN_PROGRESS, así que el poller no lo vuelve a abrir. Viaje sin guía no pasa por acá.
    private Waybill finishedWaybillOn(Vehicle vehicle, LocalDate day) {
        List<Waybill> found = em.createQuery("""
                        select w from Waybill w
                        where w.vehicle = :vehicle and w.tripDate = :day and w.status = :status
                        order by w.id
                        """, Waybill.class)
                .setParameter("vehicle", vehicle)
                .setParameter("day", day)
                .setParameter("status", WaybillStatus.FINISHED)
                .setMaxResults(1)
                .getResultList();
        if (!found.isEmpty()) {
            return found.get(0);
        }
        Waybill sample = em.createQuery("""
                        select w from Waybill w
                        where w.company = :company and w.originLocality is not null
                        order by w.id
                        """, Waybill.class)
                .setParameter("company", vehicle.getCompany())
                .setMaxResults(1)
                .getSingleResult();
        Waybill waybill = new Waybill();
        waybill.setCompany(vehicle.getCompany());
        waybill.setVehicle(vehicle);
        waybill.setIndustry(sample.getIndustry());
        waybill.setCargoType(sample.getCargoType());
        waybill.setVolume(new BigDecimal("15000.00"));
        waybill.setTripDate(day);
        waybill.setOrigin(sample.getOrigin());
        waybill.setDestination(sample.getDestination());
        waybill.setOriginLocality(sample.getOriginLocality());
        waybill.setDestinationLocality(sample.getDestinationLocality());
        waybill.setOriginLatitude(sample.getOriginLatitude());
        waybill.setOriginLongitude(sample.getOriginLongitude());
        waybill.setDestinationLatitude(sample.getDestinationLatitude());
        waybill.setDestinationLongitude(sample.getDestinationLongitude());
        if (sample.getOriginLatitude() != null && sample.getOriginLongitude() != null
                && sample.getDestinationLatitude() != null && sample.getDestinationLongitude() != null) {
            waybill.setPlannedRoute(GEOMETRY.createLineString(new Coordinate[] {
                    new Coordinate(sample.getOriginLongitude(), sample.getOriginLatitude()),
                    new Coordinate(sample.getDestinationLongitude(), sample.getDestinationLatitude())
            }));
        }
        waybill.setStatus(WaybillStatus.FINISHED);
        waybill.setCreatedBy("seed-case");
        waybill.setCreatedAt(day.atTime(8, 0));
        em.persist(waybill);
        return waybill;
    }

    private void positions(List<Waybill> todayTrips) {
        for (Waybill waybill : todayTrips) {
            double lat1 = waybill.getOriginLatitude();
            double lon1 = waybill.getOriginLongitude();
            double lat2 = waybill.getDestinationLatitude();
            double lon2 = waybill.getDestinationLongitude();
            Instant start = waybill.getTripDate().atTime(8, 0).atZone(URUGUAY).toInstant();
            for (int step = 1; step <= 6; step++) {
                double t = step / 7.0;
                Position position = Position.builder()
                        .id("seed-pos-" + waybill.getId() + "-" + step)
                        .licensePlate(waybill.getVehicle().getLicensePlate())
                        .measuredAt(start.plusSeconds(step * 600L))
                        .waybillId(waybill.getId())
                        .location(GEOMETRY.createPoint(new Coordinate(
                                lon1 + (lon2 - lon1) * t,
                                lat1 + (lat2 - lat1) * t)))
                        .build();
                em.persist(position);
            }
        }
    }

    private static InspectionCase baseCase(Vehicle vehicle, ViolationType type, InspectionCaseStatus status,
                                           Instant detectedAt) {
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setType(type);
        inspectionCase.setStatus(status);
        inspectionCase.setCompany(vehicle.getCompany());
        inspectionCase.setVehicle(vehicle);
        inspectionCase.setDetectedAt(detectedAt);
        if (status != InspectionCaseStatus.DETECTADA) {
            inspectionCase.setNotificationDate(LocalDate.ofInstant(detectedAt, URUGUAY));
        }
        return inspectionCase;
    }

    private static String evidence(ViolationType type, Vehicle vehicle, LocalDate day) {
        String plate = vehicle.getLicensePlate();
        if (type == ViolationType.VEHICULO_SIN_HABILITACION) {
            return "Vehículo " + plate + " circuló el " + day + " con el PNC o la ITV vencidos.";
        }
        return "Vehículo " + plate + " registró actividad el " + day + " sin un viaje asignado y en curso.";
    }

    /**
     * 30 confirmados, 18 notificados, 16 en descargo, 16 detectados y 10 desestimados.
     * Hay más confirmados que desestimados. Los cuatro tipos y los cinco estados aparecen;
     * el exceso queda confirmado, que es un estado que el poller no vuelve a tocar.
     */
    static InspectionCaseStatus statusAt(int index) {
        if (index < 30) {
            return InspectionCaseStatus.CONFIRMADA;
        }
        if (index < 48) {
            return InspectionCaseStatus.NOTIFICADA;
        }
        if (index < 64) {
            return InspectionCaseStatus.EN_DESCARGO;
        }
        if (index < 80) {
            return InspectionCaseStatus.DETECTADA;
        }
        return InspectionCaseStatus.DESESTIMADA;
    }

    private List<Vehicle> excessVehicles(Map<Long, List<Vehicle>> vehicles) {
        List<Vehicle> excess = new ArrayList<>();
        for (int i = 0; i < NEW_VEHICLES; i++) {
            if (excessIndex(i)) {
                excess.add(findPlate(vehicles, plate(i)));
            }
        }
        return excess;
    }

    private List<Vehicle> healthyVehicles(Map<Long, List<Vehicle>> vehicles) {
        List<Vehicle> healthy = new ArrayList<>();
        for (int i = 0; i < NEW_VEHICLES; i++) {
            if (!excessIndex(i)) {
                healthy.add(findPlate(vehicles, plate(i)));
            }
        }
        return healthy;
    }

    private static Vehicle findPlate(Map<Long, List<Vehicle>> vehicles, String plate) {
        for (List<Vehicle> fleet : vehicles.values()) {
            for (Vehicle vehicle : fleet) {
                if (plate.equals(vehicle.getLicensePlate())) {
                    return vehicle;
                }
            }
        }
        throw new IllegalStateException("missing vehicle " + plate);
    }

    private static Vehicle healthy(List<Vehicle> fleet) {
        for (Vehicle vehicle : fleet) {
            if (!excessPlate(vehicle.getLicensePlate()) && !demoPlate(vehicle.getLicensePlate())) {
                return vehicle;
            }
        }
        throw new IllegalStateException("company without a vehicle that can travel today");
    }

    private static WaybillStatus statusFor(int n, boolean todayTrip, int todayIndex) {
        if (todayTrip) {
            return todayIndex < 3 ? WaybillStatus.IN_PROGRESS : WaybillStatus.ASSIGNED;
        }
        int slot = n % 10;
        if (slot == 0) {
            return WaybillStatus.PENDING_ASSIGNMENT;
        }
        if (slot == 1) {
            return WaybillStatus.ASSIGNED;
        }
        if (slot == 2) {
            return WaybillStatus.IN_PROGRESS;
        }
        return WaybillStatus.FINISHED;
    }

    static String plate(int index) {
        return String.format("STP %04d", PLATE_START + index);
    }

    static boolean excessIndex(int index) {
        return index % 7 == 0;
    }

    static boolean excessPlate(String plate) {
        for (int i = 0; i < NEW_VEHICLES; i++) {
            if (excessIndex(i) && plate(i).equals(plate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean demoPlate(String plate) {
        for (String demo : DEMO_PLATES) {
            if (demo.equals(plate)) {
                return true;
            }
        }
        return false;
    }

    /** Mismo id que datos-prueba/generar-pesajes.py para el pesaje de exceso n (1 a 24). */
    static String weighingId(int n) {
        return String.format("f15e0001-0000-4000-8000-%012d", n);
    }

    static String excessDetectionKey(String weighingId) {
        return DetectionKey.perFact(ExcessWeightRule.RULE, weighingId).value();
    }

    private static String place(Locality locality) {
        return locality.getName() + ", " + locality.getDepartment();
    }

    private static void require(Map<String, Industry> industries, String name) {
        if (!industries.containsKey(name)) {
            throw new IllegalStateException("industry not in the catalog: " + name);
        }
    }

    private static void requireCargo(Map<String, CargoType> cargoTypes, String name) {
        if (!cargoTypes.containsKey(name)) {
            throw new IllegalStateException("cargo type not in the catalog: " + name);
        }
    }

    private static CompanySpec spec(String rut, String name, String registration, String industry, String cargo,
                                    String extraIndustry, String extraCargo) {
        return new CompanySpec(rut, name, registration, industry, cargo, extraIndustry, extraCargo);
    }

    private record CompanySpec(String rut, String name, String registration, String industry, String cargo,
                               String extraIndustry, String extraCargo) {
    }
}
