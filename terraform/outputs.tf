output "public_ip" {
  description = "Public IP address of the LEARNKNOW cloud host"
  value       = azurerm_public_ip.learnknow.ip_address
}

output "api_gateway_url" {
  description = "Publicly accessible API Gateway URL"
  value       = "http://${azurerm_public_ip.learnknow.fqdn}:8080"
}

output "eureka_dashboard_url" {
  description = "Publicly accessible Eureka Dashboard URL"
  value       = "http://${azurerm_public_ip.learnknow.fqdn}:8761"
}

output "ssh_command" {
  description = "SSH command to inspect logs or containers on the VM"
  value       = "ssh ${var.admin_username}@${azurerm_public_ip.learnknow.ip_address}"
}
