<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\ServicesSupport\Application\Services\ConversationService;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Http\Requests\AddMemberRequest;
use App\Modules\ServicesSupport\Http\Requests\CreateConversationRequest;
use App\Modules\ServicesSupport\Http\Requests\MarkReadRequest;
use App\Modules\ServicesSupport\Http\Resources\ConversationResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Auth\Access\AuthorizationException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class ConversationController extends BaseApiController
{
    public function __construct(
        private readonly ConversationService $conversationService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $perPage = min(max((int) $request->integer('per_page', 50), 1), 100);
        $conversations = $this->conversationService->listUserConversations($request->user(), $perPage);

        return $this->success(
            ConversationResource::collection($conversations)->resolve($request),
        );
    }

    public function store(CreateConversationRequest $request): JsonResponse
    {
        $user = $request->user();
        $type = $request->input('type');

        if ($type === 'direct') {
            $recipient = User::resolveByIdentifier((string) $request->input('recipient_id'), $user->institution_id);
            if (! $recipient) {
                abort(404, 'Recipient user not found.');
            }

            $conversation = $this->conversationService->createOrGetDirect($user, $recipient);

            return $this->created(new ConversationResource($conversation));
        }

        if ($type === 'group') {
            $memberIdentifiers = $request->input('member_ids', []);
            $memberUsers = [];
            $seenIds = [];
            foreach ($memberIdentifiers as $identifier) {
                $found = User::resolveByIdentifier((string) $identifier, $user->institution_id);
                if ($found && ! isset($seenIds[$found->id])) {
                    $seenIds[$found->id] = true;
                    $memberUsers[] = $found;
                }
            }

            if ($memberUsers === []) {
                return $this->error('No valid members found for group conversation.', 422, 'INVALID_MEMBERS');
            }

            $conversation = $this->conversationService->createGroup(
                $user,
                (string) $request->input('title'),
                $memberUsers,
            );

            return $this->created(new ConversationResource($conversation));
        }

        if ($type === 'department_support') {
            $deptIdentifier = (string) $request->input('department_id');
            $department = Department::query()
                ->where('institution_id', $user->institution_id)
                ->where(function ($q) use ($deptIdentifier): void {
                    $q->where('public_id', $deptIdentifier);
                    if (ctype_digit($deptIdentifier)) {
                        $q->orWhere('id', (int) $deptIdentifier);
                    }
                })
                ->first();

            if (! $department) {
                return $this->error('Department not found.', 404, 'DEPARTMENT_NOT_FOUND');
            }

            $staffUsers = User::query()
                ->where('institution_id', $user->institution_id)
                ->where('id', '!=', $user->id)
                ->whereHas('roles', function ($q): void {
                    $q->whereIn('slug', ['department_head', 'student_affairs_staff', 'support_agent', 'university_admin']);
                })
                ->limit(10)
                ->get();

            if ($staffUsers->isEmpty()) {
                return $this->error('No support staff available for this department.', 422, 'NO_DEPARTMENT_STAFF');
            }

            $conversation = $this->conversationService->createDepartmentSupport(
                $user,
                $department,
                $staffUsers->all(),
                $request->input('title') ? (string) $request->input('title') : null,
            );

            return $this->created(new ConversationResource($conversation));
        }

        return $this->error('Unsupported conversation type.', 422, 'INVALID_TYPE');
    }

    public function show(Request $request, string $conversation): JsonResponse
    {
        $conv = $this->findAuthorizedConversation($request->user(), $conversation);

        $conv->load([
            'lastMessage.sender',
            'lastMessage.replyTo.sender',
            'members' => function ($q): void {
                $q->whereNull('left_at')->with('user.roles');
            },
        ]);

        return $this->success(new ConversationResource($conv));
    }

    public function markRead(MarkReadRequest $request, string $conversation): JsonResponse
    {
        $conv = $this->findAuthorizedConversation($request->user(), $conversation);

        $this->conversationService->markRead(
            $request->user(),
            $conv,
            $request->input('last_message_id'),
        );

        return $this->success(['read' => true]);
    }

    public function addMember(AddMemberRequest $request, string $conversation): JsonResponse
    {
        $conv = $this->findAuthorizedConversation($request->user(), $conversation);

        $target = User::resolveByIdentifier((string) $request->input('user_id'), $request->user()->institution_id);
        if (! $target) {
            abort(404, 'User not found.');
        }

        $this->conversationService->addMember($request->user(), $conv, $target);

        return $this->success(['added' => true]);
    }

    public function removeMember(Request $request, string $conversation, string $user): JsonResponse
    {
        $conv = $this->findAuthorizedConversation($request->user(), $conversation);

        $target = User::resolveByIdentifier($user, $request->user()->institution_id);
        if (! $target) {
            abort(404, 'User not found.');
        }

        $this->conversationService->removeMember($request->user(), $conv, $target);

        return $this->success(['removed' => true]);
    }

    private function findAuthorizedConversation(\App\Modules\Identity\Domain\Models\User $user, string $publicId): Conversation
    {
        $conv = Conversation::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $publicId)
            ->firstOrFail();

        $isMember = ConversationMember::query()
            ->where('conversation_id', $conv->id)
            ->where('user_id', $user->id)
            ->whereNull('left_at')
            ->exists();

        if (! $isMember) {
            throw new AuthorizationException('You are not an active member of this conversation.');
        }

        return $conv;
    }
}
