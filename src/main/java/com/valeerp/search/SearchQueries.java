package com.valeerp.search;

import com.valeerp.accounting.InvoiceDocument;
import com.valeerp.kernel.api.PageQueryFactory;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerType;
import com.valeerp.sales.SaleOrder;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.Sale;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Consultas JPQL de búsqueda; el filtro de compañía activa se aplica automáticamente. */
@Repository
public class SearchQueries {

    private static final String PARTNERS = """
            select p.id from Partner p where lower(p.name) like :q escape '\\'
               or lower(p.tradeName) like :q escape '\\'
               or lower(p.documentNumber) like :q escape '\\'
               or lower(p.email) like :q escape '\\'""";
    private static final String CUSTOMERS = """
            select c.id from Customer c where lower(c.fullName) like :q escape '\\'
               or lower(c.documentNumber) like :q escape '\\'
               or lower(c.email) like :q escape '\\'""";

    private final EntityManager em;

    public SearchQueries(EntityManager em) {
        this.em = em;
    }

    public List<Partner> customers(String term, int limit) {
        return em.createQuery("""
                        select p from Partner p
                        where p.partnerType = :type and p.deletedAt is null and p.id in (""" + PARTNERS + """
                        ) order by p.name, p.id""", Partner.class)
                .setParameter("type", PartnerType.CUSTOMER)
                .setParameter("q", PageQueryFactory.likePattern(term))
                .setMaxResults(limit).getResultList();
    }

    public List<Sale> sales(String term, int limit) {
        return find("""
                select s from Sale s
                where s.id = :id or s.clientId in (""" + CUSTOMERS + """
                ) or exists (select d.id from SalesDocument d where d.sale = s
                    and (lower(d.number) like :q escape '\\' or lower(concat(d.series, '-', d.number)) like :q escape '\\'))
                order by s.saleDate desc, s.id desc""", Sale.class, term, limit);
    }

    public List<SaleOrder> saleOrders(String term, int limit) {
        return find("""
                select o from SaleOrder o
                where o.id = :id or o.partnerId in (""" + PARTNERS + """
                ) or lower(o.notes) like :q escape '\\'
                  or exists (select d.id from SaleOrderDocument d where d.saleOrder = o
                    and lower(concat(d.series, '-', d.number)) like :q escape '\\')
                order by o.createdAt desc, o.id desc""", SaleOrder.class, term, limit);
    }

    public List<InvoiceDocument> invoices(String term, int limit) {
        return find("""
                select i from InvoiceDocument i
                where i.id = :id or lower(i.documentNumber) like :q escape '\\' or i.partnerId in (""" + PARTNERS + """
                ) order by i.issueDate desc, i.id desc""", InvoiceDocument.class, term, limit);
    }

    public List<AccountsReceivable> receivables(String term, int limit) {
        return find("""
                select r from AccountsReceivable r join fetch r.sale s
                where r.id = :id or s.clientId in (""" + CUSTOMERS + """
                ) order by s.saleDate desc, r.id desc""", AccountsReceivable.class, term, limit);
    }

    private <T> List<T> find(String jpql, Class<T> type, String term, int limit) {
        return em.createQuery(jpql, type)
                .setParameter("q", PageQueryFactory.likePattern(term))
                .setParameter("id", idOf(term))
                .setMaxResults(limit).getResultList();
    }

    private static Long idOf(String term) {
        String digits = term.replaceFirst("^(?i)(cxc-|#)", "");
        return digits.matches("\\d{1,18}") ? Long.valueOf(digits) : -1L;
    }
}
