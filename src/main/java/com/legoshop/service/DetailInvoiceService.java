package com.legoshop.service;

import com.legoshop.repository.DetailInvoiceRepository;
import com.legoshop.dto.BUSResult;
import com.legoshop.dto.DetailInvoiceDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.util.AppMessages;

import java.util.ArrayList;

public class DetailInvoiceService extends BaseService<DetailInvoiceDTO, Integer> {
    private static final DetailInvoiceService INSTANCE = new DetailInvoiceService();

    public static DetailInvoiceService getInstance() {
        return INSTANCE;
    }

    @Override
    public ArrayList<DetailInvoiceDTO> getAll() {
        return DetailInvoiceRepository.getInstance().getAll();
    }

    @Override
    protected Integer getKey(DetailInvoiceDTO obj) {
        return obj.getInvoiceId();
    }

    public BUSResult getAllDetailInvoiceByInvoiceId(int invoiceId) {
        if (invoiceId <= 0)
            return new BUSResult(BUSOperationResult.INVALID_PARAMS, AppMessages.INVALID_PARAMS, new ArrayList<>());
        ArrayList<DetailInvoiceDTO> detailInvoices = DetailInvoiceRepository.getInstance()
                .getAllDetailInvoiceByInvoiceId(invoiceId);
        if (detailInvoices.isEmpty())
            return new BUSResult(BUSOperationResult.NOT_FOUND, AppMessages.NOT_FOUND, new ArrayList<>());
        return new BUSResult(BUSOperationResult.SUCCESS, AppMessages.INVOICE_DETAIL_LOAD_SUCCESS, detailInvoices);
    }

    @Override
    public DetailInvoiceDTO getById(Integer id) {
        if (id == null || id <= 0)
            return null;
        return DetailInvoiceRepository.getInstance().getById(id);
    }
}
