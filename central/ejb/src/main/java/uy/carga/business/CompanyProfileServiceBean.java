package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import uy.carga.business.dto.CompanyProfileData;
import uy.carga.business.dto.CompanyProfileView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Company;
import uy.carga.domain.UserRole;
import uy.carga.persistence.CatalogDaoLocal;

/**
 * El ciudadano responsable consulta y actualiza razón social, nombre público, Nro. de empresa
 * y dirección (letra, Perfil de la Empresa). El RUT no se toca. La autorización está en este
 * bean (AD-05): otro rol, o un ciudadano sin empresa, no pasa.
 */
@Stateless
public class CompanyProfileServiceBean implements CompanyProfileServiceLocal {

    @EJB
    private CatalogDaoLocal catalogDao;

    @Override
    public CompanyProfileView get(Actor actor) throws AccessDeniedException, BusinessException {
        requireCitizen(actor);
        return view(companyOf(actor));
    }

    @Override
    public CompanyProfileView update(Actor actor, CompanyProfileData data) throws AccessDeniedException, BusinessException {
        requireCitizen(actor);
        Company company = companyOf(actor);
        apply(company, data);
        return view(catalogDao.save(company));
    }

    private Company companyOf(Actor actor) throws BusinessException {
        Company company = catalogDao.findCompany(actor.getCompanyId());
        if (company == null) {
            throw new BusinessException("Empresa no encontrada.");
        }
        return company;
    }

    private static void apply(Company company, CompanyProfileData data) throws BusinessException {
        if (data == null) {
            throw new BusinessException("Datos de la empresa requeridos.");
        }
        if (data.getName() == null || data.getName().isBlank()) {
            throw new BusinessException("La razón social es obligatoria.");
        }
        String name = limited(data.getName(), "La razón social", 200);
        String publicName = limited(data.getPublicName(), "El nombre público", 200);
        String registrationNumber = limited(data.getRegistrationNumber(), "El Nro. de empresa", 50);
        String address = limited(data.getAddress(), "La dirección", 300);
        company.setName(name);
        company.setPublicName(publicName);
        company.setRegistrationNumber(registrationNumber);
        company.setAddress(address);
    }

    private static void requireCitizen(Actor actor) throws AccessDeniedException {
        if (actor == null || actor.getRole() != UserRole.CITIZEN || actor.getCompanyId() == null) {
            throw new AccessDeniedException("Solo el ciudadano responsable de la empresa puede gestionar su perfil.");
        }
    }

    // Misma regla que el alta del funcionario. Vacío queda null.
    private static String limited(String value, String label, int max) throws BusinessException {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new BusinessException(label + " no puede tener más de " + max + " caracteres.");
        }
        return trimmed;
    }

    static CompanyProfileView view(Company company) {
        return new CompanyProfileView(company.getId(), company.getRut(), company.getName(), company.getPublicName(),
                company.getRegistrationNumber(), company.getAddress());
    }
}
