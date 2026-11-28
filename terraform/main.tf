terraform {
  required_version = ">= 1.5.0"

  required_providers {
    azurerm = {
      source  = "hashicorp/azurerm"
      version = "~> 4.0"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }
}

provider "azurerm" {
  features {}
  subscription_id = var.subscription_id
}

resource "random_string" "suffix" {
  length  = 5
  upper   = false
  special = false
}

resource "azurerm_resource_group" "learnknow" {
  name     = var.resource_group_name
  location = var.location
  tags = {
    project = "learnknow"
    review  = "review-3"
  }
}

resource "azurerm_virtual_network" "learnknow" {
  name                = "learnknow-vnet"
  address_space       = ["10.10.0.0/16"]
  location            = azurerm_resource_group.learnknow.location
  resource_group_name = azurerm_resource_group.learnknow.name
}

resource "azurerm_subnet" "learnknow" {
  name                 = "learnknow-subnet"
  resource_group_name  = azurerm_resource_group.learnknow.name
  virtual_network_name = azurerm_virtual_network.learnknow.name
  address_prefixes     = ["10.10.1.0/24"]
}

resource "azurerm_public_ip" "learnknow" {
  name                = "learnknow-pip"
  location            = azurerm_resource_group.learnknow.location
  resource_group_name = azurerm_resource_group.learnknow.name
  allocation_method   = "Static"
  sku                 = "Standard"
  domain_name_label   = "learnknow-api-${random_string.suffix.result}"
}

resource "azurerm_network_security_group" "learnknow" {
  name                = "learnknow-nsg"
  location            = azurerm_resource_group.learnknow.location
  resource_group_name = azurerm_resource_group.learnknow.name

  security_rule {
    name                       = "AllowSSH"
    priority                   = 100
    direction                  = "Inbound"
    access                     = "Allow"
    protocol                   = "Tcp"
    source_port_range          = "*"
    destination_port_range     = "22"
    source_address_prefix      = "*"
    destination_address_prefix = "*"
  }

  security_rule {
    name                       = "AllowAPIGateway"
    priority                   = 110
    direction                  = "Inbound"
    access                     = "Allow"
    protocol                   = "Tcp"
    source_port_range          = "*"
    destination_port_range     = "8080"
    source_address_prefix      = "*"
    destination_address_prefix = "*"
  }

  security_rule {
    name                       = "AllowEurekaDashboard"
    priority                   = 120
    direction                  = "Inbound"
    access                     = "Allow"
    protocol                   = "Tcp"
    source_port_range          = "*"
    destination_port_range     = "8761"
    source_address_prefix      = "*"
    destination_address_prefix = "*"
  }
}

resource "azurerm_network_interface" "learnknow" {
  name                = "learnknow-nic"
  location            = azurerm_resource_group.learnknow.location
  resource_group_name = azurerm_resource_group.learnknow.name

  ip_configuration {
    name                          = "internal"
    subnet_id                     = azurerm_subnet.learnknow.id
    private_ip_address_allocation = "Dynamic"
    public_ip_address_id          = azurerm_public_ip.learnknow.id
  }
}

resource "azurerm_network_interface_security_group_association" "learnknow" {
  network_interface_id      = azurerm_network_interface.learnknow.id
  network_security_group_id = azurerm_network_security_group.learnknow.id
}

resource "azurerm_linux_virtual_machine" "learnknow" {
  name                            = "learnknow-cloud-vm"
  resource_group_name             = azurerm_resource_group.learnknow.name
  location                        = azurerm_resource_group.learnknow.location
  size                            = var.vm_size
  admin_username                  = var.admin_username
  disable_password_authentication = true

  network_interface_ids = [
    azurerm_network_interface.learnknow.id,
  ]

  admin_ssh_key {
    username   = var.admin_username
    public_key = file(var.ssh_public_key_path)
  }

  os_disk {
    caching              = "ReadWrite"
    storage_account_type = "Standard_LRS"
    disk_size_gb         = 40
  }

  source_image_reference {
    publisher = "Canonical"
    offer     = "ubuntu-24_04-lts"
    sku       = "server"
    version   = "latest"
  }

  custom_data = base64encode(templatefile("${path.module}/cloud-init.sh", {
    git_repo_url = var.git_repo_url
    jwt_secret   = var.jwt_secret
    db_password  = var.db_password
  }))
}
