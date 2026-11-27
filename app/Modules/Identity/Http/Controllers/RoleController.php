<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Domain\Models\Permission;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Http\Resources\RoleResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class RoleController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $roles = Role::query()->orderBy('id')->get();

        return $this->success(RoleResource::collection($roles));
    }

    public function matrix(Request $request): JsonResponse
    {
        $roles = Role::query()->with('permissions')->orderBy('id')->get();

        $matrix = $roles->map(fn (Role $role) => [
            'id' => $role->id,
            'slug' => $role->slug,
            'name' => $role->name,
            'scope_level' => $role->scope_level,
            'is_system' => (bool) $role->is_system,
            'permissions' => $role->permissions->map(fn ($p) => [
                'id' => $p->id,
                'slug' => $p->slug,
                'name' => $p->name,
                'module' => $p->module,
            ]),
        ]);

        return $this->success($matrix);
    }

    public function permissions(Request $request): JsonResponse
    {
        $permissions = Permission::query()->orderBy('module')->orderBy('id')->get();

        return $this->success($permissions->map(fn (Permission $p) => [
            'id' => $p->id,
            'slug' => $p->slug,
            'name' => $p->name,
            'module' => $p->module,
        ]));
    }
}
