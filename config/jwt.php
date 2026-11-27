<?php

return [
    'algorithm' => 'RS256',

    'active_kid' => env('JWT_ACTIVE_KID', 'k1'),

    'keys' => [
        'k1' => [
            'private' => env('JWT_PRIVATE_KEY'),
            'public' => env('JWT_PUBLIC_KEY'),
        ],
    ],

    'access_ttl' => 900,

    'refresh_ttl_days' => 14,

    'leeway_seconds' => 5,

    'issuer' => env('APP_URL', 'http://localhost'),
];
