<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Identity\Domain\Models\Institution;
use Illuminate\Contracts\Pagination\LengthAwarePaginator;

final class InstitutionService
{
    public function paginate(int $perPage = 15): LengthAwarePaginator
    {
        return Institution::query()->latest('id')->paginate($perPage);
    }

    public function create(array $data): Institution
    {
        return Institution::create($data);
    }
}
