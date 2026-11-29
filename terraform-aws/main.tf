terraform {
  required_version = ">= 1.5.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

provider "aws" {
  region = var.aws_region
}

data "aws_ami" "ubuntu" {
  most_recent = true
  owners      = ["099720109477"] # Canonical

  filter {
    name   = "name"
    values = ["ubuntu/images/hvm-ssd-gp3/ubuntu-noble-24.04-amd64-server-*"]
  }

  filter {
    name   = "virtualization-type"
    values = ["hvm"]
  }
}

resource "aws_key_pair" "learnknow" {
  key_name   = "learnknow-review3-key"
  public_key = file(var.ssh_public_key_path)
}

resource "aws_security_group" "learnknow" {
  name        = "learnknow-review3-sg"
  description = "Allow SSH, API Gateway (8080), and Eureka Dashboard (8761)"

  ingress {
    description = "SSH"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "API Gateway"
    from_port   = 8080
    to_port     = 8080
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "Eureka Dashboard"
    from_port   = 8761
    to_port     = 8761
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name    = "learnknow-review3-sg"
    Project = "learnknow"
  }
}

resource "aws_instance" "learnknow" {
  ami                         = data.aws_ami.ubuntu.id
  instance_type               = var.instance_type
  key_name                    = aws_key_pair.learnknow.key_name
  vpc_security_group_ids      = [aws_security_group.learnknow.id]
  associate_public_ip_address = true

  root_block_device {
    volume_size = 30
    volume_type = "gp3"
  }

  user_data = templatefile("${path.module}/../terraform/cloud-init.sh", {
    git_repo_url = var.git_repo_url
    jwt_secret   = var.jwt_secret
    db_password  = var.db_password
  })

  tags = {
    Name    = "learnknow-review3-ec2"
    Project = "learnknow"
  }
}
