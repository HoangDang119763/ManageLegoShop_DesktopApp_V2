package com.legoshop.service;

import com.legoshop.repository.ModuleRepository;
import com.legoshop.dto.ModuleDTO;

import java.util.ArrayList;

public class ModuleService extends BaseService<ModuleDTO, Integer> {
    private static final ModuleService INSTANCE = new ModuleService();
    private static final ArrayList<ModuleDTO> MODULE_CACHE = new ArrayList<>();

    private ModuleService() {
    }

    public static ModuleService getInstance() {
        return INSTANCE;
    }

    public void loadCache() {
        if (!MODULE_CACHE.isEmpty())
            MODULE_CACHE.clear();
        MODULE_CACHE.addAll(ModuleRepository.getInstance().getAll());
    }

    @Override
    public ArrayList<ModuleDTO> getAll() {
        return MODULE_CACHE;
    }

    @Override
    protected Integer getKey(ModuleDTO obj) {
        return obj.getId();
    }

    @Override
    public ModuleDTO getById(Integer id) {
        if (id == null || id <= 0)
            return null;
        if (MODULE_CACHE.isEmpty()) {
            loadCache();
        }
        return MODULE_CACHE.stream().filter(m -> m.getId() == id).findFirst().orElse(null);
    }
}
