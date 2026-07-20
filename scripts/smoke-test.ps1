# AI 文献阅读器 冒烟测试
# 用法：.\smoke-test.ps1 [-BaseUrl http://localhost:8080]
param([string]$BaseUrl = "http://localhost:8080")

$ErrorActionPreference = "Continue"
$jsonHeaders = @{ "Content-Type" = "application/json" }

Write-Host "=== AI 文献阅读器 冒烟测试 ===" -ForegroundColor Cyan
Write-Host "Base URL: $BaseUrl"

# 1. 健康检查
Write-Host "`n[1/6] 健康检查..." -ForegroundColor Yellow
try {
    $health = Invoke-RestMethod -Uri "$BaseUrl/actuator/health" -Method Get
    Write-Host "  状态: $($health.status)" -ForegroundColor Green
} catch {
    Write-Host "  FAIL: $_" -ForegroundColor Red
}

# 2. 文档列表（初始为空）
Write-Host "`n[2/6] 获取文档列表..." -ForegroundColor Yellow
try {
    $docs = Invoke-RestMethod -Uri "$BaseUrl/api/documents" -Method Get
    Write-Host "  文档数量: $($docs.data.Count)" -ForegroundColor Green
} catch {
    Write-Host "  FAIL: $_" -ForegroundColor Red
}

# 3. 上传 PDF（需要测试用 PDF 文件）
Write-Host "`n[3/6] 上传 PDF..." -ForegroundColor Yellow
$pdfPath = "$PSScriptRoot\..\data\test.pdf"
if (-not (Test-Path $pdfPath)) {
    Write-Host "  SKIP: 测试 PDF 不存在 ($pdfPath)，请放入测试文件后重试" -ForegroundColor DarkYellow
} else {
    try {
        $uploadResult = Invoke-RestMethod -Uri "$BaseUrl/api/documents" -Method Post -Form @{
            file = Get-Item $pdfPath
        }
        $docId = $uploadResult.data.id
        $status = $uploadResult.data.status
        Write-Host "  文档ID: $docId 状态: $status" -ForegroundColor Green

        # 4. 轮询状态
        Write-Host "`n[4/6] 轮询解析状态..." -ForegroundColor Yellow
        $maxRetry = 20
        for ($i = 0; $i -lt $maxRetry; $i++) {
            Start-Sleep -Seconds 3
            $st = Invoke-RestMethod -Uri "$BaseUrl/api/documents/$docId/status" -Method Get
            Write-Host "  轮询 #$($i+1): $($st.data.status) 页数: $($st.data.pageCount)"
            if ($st.data.status -eq "READY") {
                Write-Host "  解析完成 " -ForegroundColor Green
                break
            }
            if ($st.data.status -eq "FAILED") {
                Write-Host "  解析失败: $($st.data.errorMessage)" -ForegroundColor Red
                break
            }
        }

        # 5. 发起问答
        Write-Host "`n[5/6] 发起问答..." -ForegroundColor Yellow
        $chatBody = @{
            documentId = $docId
            question = "请总结这篇论文的核心内容"
            conversationId = "test-conversation"
        } | ConvertTo-Json
        try {
            $answer = Invoke-RestMethod -Uri "$BaseUrl/api/chat" -Method Post -Headers $jsonHeaders -Body $chatBody
            Write-Host "  答案长度: $($answer.data.answer.Length) 字符" -ForegroundColor Green
            Write-Host "  引用数量: $($answer.data.citations.Count)" -ForegroundColor Green
            if ($answer.data.citations.Count -gt 0) {
                foreach ($c in $answer.data.citations) {
                    Write-Host "    - 第$($c.page)页: $($c.content.Substring(0, [Math]::Min(60, $c.content.Length)))... 分数: $($c.score)"
                }
            }
        } catch {
            Write-Host "  WARN: 问答失败（可能因为无 API Key）: $_" -ForegroundColor DarkYellow
        }

        # 6. 删除文档
        Write-Host "`n[6/6] 删除文档..." -ForegroundColor Yellow
        try {
            Invoke-RestMethod -Uri "$BaseUrl/api/documents/$docId" -Method Delete
            Write-Host "  删除成功 " -ForegroundColor Green
        } catch {
            Write-Host "  FAIL: $_" -ForegroundColor Red
        }
    } catch {
        Write-Host "  FAIL: $_" -ForegroundColor Red
    }
}

Write-Host "`n=== 冒烟测试完成 ===" -ForegroundColor Cyan
