variable "aws_region" {
  description = "AWS region to deploy LEARNKNOW EC2"
  type        = string
  default     = "us-east-1"
}

variable "instance_type" {
  description = "EC2 instance type (m7i-flex.large is Free Tier eligible with 8 GB RAM)"
  type        = string
  default     = "m7i-flex.large"
}

variable "ssh_public_key_path" {
  description = "Path to SSH public key"
  type        = string
  default     = "~/.ssh/id_rsa.pub"
}

variable "git_repo_url" {
  description = "GitHub repository URL"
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
