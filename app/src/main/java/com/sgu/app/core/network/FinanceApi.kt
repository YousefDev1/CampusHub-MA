package com.sgu.app.core.network

suspend fun SguApiClient.getFinanceAssessments(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<FinanceAssessmentDto>> = executeJson(
    method = "GET",
    path = "/finance/assessments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(FinanceAssessmentDto.serializer()),
)

suspend fun SguApiClient.getFinanceTransactions(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<PaymentTransactionDto>> = executeJson(
    method = "GET",
    path = "/finance/transactions",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(PaymentTransactionDto.serializer()),
)

suspend fun SguApiClient.createPaymentIntent(
    request: CreatePaymentIntentRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<PaymentIntentDto> = executeJson(
    method = "POST",
    path = "/finance/payment-intents",
    jsonBody = json.encodeToString(CreatePaymentIntentRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(PaymentIntentDto.serializer()),
).map { it.data }

suspend fun SguApiClient.requestRefund(
    request: RefundRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/finance/refunds",
    jsonBody = json.encodeToString(RefundRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
)
