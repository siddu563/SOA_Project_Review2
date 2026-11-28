variable "subscription_id" {
  description = "Azure Subscription ID (or set ARM_SUBSCRIPTION_ID env var)"
  type        = string
  default     = null
}

variable "resource_group_name" {
  description = "Azure Resource Group name for LEARNKNOW deployment"
  type        = string
  default     = "learnknow-review3-rg"
}

variable "location" {
  description = "Azure region"
  type        = string
  default     = "centralindia"
}

variable "vm_size" {
  description = "Azure VM size capable of running all Dockerized Spring Boot services"
  type        = string
  default     = "Standard_B2ms"
}

variable "admin_username" {
  description = "Admin SSH username"
  type        = string
  default     = "azureuser"
}

variable "ssh_public_key_path" {
  description = "Path to SSH public key for VM access"
  type        = string
  default     = "~/.ssh/id_rsa.pub"
}

variable "git_repo_url" {
  description = "GitHub repository URL to clone and deploy"
  type        = string
  default     = "https://github.com/siddu563/SOA_Project_Review2.git"
}

variable "jwt_secret" {
  description = "HMAC-SHA256 JWT secret (min 32 chars)"
  type        = string
  sensitive   = true
  default     = "learnknow-super-secure-production-jwt-secret-key-32chars!"
}

variable "db_password" {
  description = "PostgreSQL password for containerized databases"
  type        = string
  sensitive   = true
  default     = "postgres"
}
