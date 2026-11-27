<?php

namespace Tests\Architecture;

use RecursiveDirectoryIterator;
use RecursiveIteratorIterator;
use Tests\TestCase;

class ControllerRulesTest extends TestCase
{
    public function test_controllers_never_validate_requests_inline(): void
    {
        $modulesPath = app_path('Modules');
        $iterator = new RecursiveIteratorIterator(new RecursiveDirectoryIterator($modulesPath));

        foreach ($iterator as $file) {
            if ($file->isFile() && str_ends_with($file->getFilename(), 'Controller.php')) {
                $content = file_get_contents($file->getPathname());
                $this->assertDoesNotMatchRegularExpression(
                    '/\$request->validate\s*\(/',
                    $content,
                    "Controller {$file->getFilename()} must use a FormRequest instead of inline validate()."
                );
            }
        }

        $this->assertTrue(true);
    }
}
