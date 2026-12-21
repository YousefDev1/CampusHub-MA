<?php

use Illuminate\Support\Facades\Route;

Route::get('/', function () {
    return response()->json([
        'service' => 'Campus Hub API',
        'status' => 'ok',
    ]);
});
