<?php

return [
    'algorithm' => 'RS256',

    'active_kid' => env('JWT_ACTIVE_KID', 'k1'),

    'keys' => [
        'k1' => [
            'private' => env('JWT_PRIVATE_KEY') ?: (file_exists(storage_path('keys/jwt-private.pem')) ? file_get_contents(storage_path('keys/jwt-private.pem')) : null),
            'public' => env('JWT_PUBLIC_KEY') ?: (file_exists(storage_path('keys/jwt-public.pem')) ? file_get_contents(storage_path('keys/jwt-public.pem')) : null),
        ],
    ],

    'access_ttl' => 900,

    'refresh_ttl_days' => 14,

    'leeway_seconds' => 5,

    'issuer' => env('APP_URL', 'http://localhost'),
];
